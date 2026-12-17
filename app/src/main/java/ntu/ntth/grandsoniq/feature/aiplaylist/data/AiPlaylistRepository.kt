package ntu.ntth.grandsoniq.feature.aiplaylist.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.BuildConfig
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.audio.resolveAudioUrl
import ntu.ntth.grandsoniq.core.auth.AccessControlManager
import ntu.ntth.grandsoniq.core.auth.AppPermission
import ntu.ntth.grandsoniq.core.auth.ListeningTier
import ntu.ntth.grandsoniq.core.auth.PermissionCheckResult
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.auth.PermissionDenialReason
import ntu.ntth.grandsoniq.core.auth.QuotaStatus
import ntu.ntth.grandsoniq.core.auth.QuotaType
import ntu.ntth.grandsoniq.core.auth.TierConfigAndQuotaRepository
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.Playlist
import ntu.ntth.grandsoniq.core.model.Song
import ntu.ntth.grandsoniq.core.network.CatalogHydrator
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.Collections
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.ModerationKeys
import ntu.ntth.grandsoniq.core.network.FirestoreSchema.SongFields
import ntu.ntth.grandsoniq.core.network.toSongSafe
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiMatchedSong
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistCandidateMatcher
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistFilterSpec
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistGenerationResult
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistOutcome
import ntu.ntth.grandsoniq.feature.aiplaylist.domain.AiPlaylistPromptFallback
import ntu.ntth.grandsoniq.feature.discover.data.CatalogCacheStore
import ntu.ntth.grandsoniq.feature.player.data.PlayerRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface AiPlaylistRepository {
    suspend fun warmUpCatalogCache()
    suspend fun generatePlaylist(
        prompt: String,
        playableOnlyForFreeTier: Boolean = false
    ): AiPlaylistOutcome

    suspend fun refilterCachedCatalog(
        filter: AiPlaylistFilterSpec,
        playableOnlyForFreeTier: Boolean = false
    ): List<AiMatchedSong>

    suspend fun savePlaylist(
        name: String,
        prompt: String,
        songs: List<Song>,
        isPublic: Boolean = false
    ): Result<Playlist>
}

@Singleton
class AiPlaylistRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val catalogHydrator: CatalogHydrator,
    private val catalogCacheStore: CatalogCacheStore,
    private val accessControlManager: AccessControlManager,
    private val tierConfigAndQuotaRepository: TierConfigAndQuotaRepository,
    private val playerRepository: PlayerRepository,
    private val appLocaleManager: AppLocaleManager
) : AiPlaylistRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var memoryCatalogSongs: List<Song> = emptyList()

    @Volatile
    private var memoryCatalogLoadedAtMs: Long = 0L

    override suspend fun warmUpCatalogCache() {
        loadPlayableCatalogSongs()
    }

    override suspend fun generatePlaylist(
        prompt: String,
        playableOnlyForFreeTier: Boolean
    ): AiPlaylistOutcome = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.length < MIN_PROMPT_LENGTH) {
            return@withContext AiPlaylistOutcome.Error(
                appLocaleManager.getString(R.string.ai_playlist_err_prompt_short)
            )
        }

        val freshUser = accessControlManager.fetchFreshUser(includeAdminMetadata = false)
        val config = tierConfigAndQuotaRepository.currentConfig()
        val usage = tierConfigAndQuotaRepository.currentUsage()
        val preCheck = PermissionChecker.check(
            user = freshUser,
            permission = AppPermission.GENERATE_AI_PLAYLIST,
            config = config,
            usage = usage
        )
        if (preCheck is PermissionCheckResult.Denied) {
            val localized = preCheck.localizedWith(appLocaleManager)
            accessControlManager.reportDenial(localized)
            return@withContext AiPlaylistOutcome.Denied(localized)
        }

        val activeUser = freshUser ?: run {
            val guestDenied = PermissionCheckResult.Denied(
                reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                message = appLocaleManager.getString(R.string.denial_msg_quota_guest_ai),
                messageRes = R.string.denial_msg_quota_guest_ai
            )
            accessControlManager.reportDenial(guestDenied)
            return@withContext AiPlaylistOutcome.Denied(guestDenied)
        }

        val effectiveTier = PermissionChecker.resolveEffectiveTier(activeUser)
        val filterPlayableOnly = playableOnlyForFreeTier && effectiveTier != ListeningTier.PREMIUM

        val serverResponse = try {
            callVercelAiPlaylistApi(prompt = cleanPrompt, uid = activeUser.uid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            return@withContext AiPlaylistOutcome.Error(
                message = appLocaleManager.getString(R.string.ai_playlist_err_network),
                isNetworkError = true
            )
        } catch (err: Exception) {
            return@withContext AiPlaylistOutcome.Error(
                message = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: appLocaleManager.getString(R.string.ai_playlist_err_server)
            )
        }

        when (serverResponse) {
            is ServerCallResult.Success -> {
                if (serverResponse.quotaConsumed && serverResponse.dateKey.isNotBlank()) {
                    tierConfigAndQuotaRepository.syncAiPlaylistUsageFromServer(
                        uid = activeUser.uid,
                        dateKey = serverResponse.dateKey,
                        usedToday = serverResponse.usedToday
                    )
                }

                val enforcedFilter = AiPlaylistPromptFallback.enforcePromptExclusions(
                    prompt = cleanPrompt,
                    spec = serverResponse.filter
                )
                val catalog = loadPlayableCatalogSongs()
                val matches = AiPlaylistCandidateMatcher.match(
                    catalogSongs = catalog,
                    filter = enforcedFilter,
                    playableOnlyForFreeTier = filterPlayableOnly
                )
                val status = PermissionChecker.quotaStatus(
                    user = activeUser,
                    quotaType = QuotaType.AI_PLAYLIST,
                    config = tierConfigAndQuotaRepository.currentConfig(),
                    usage = tierConfigAndQuotaRepository.currentUsage()
                )
                AiPlaylistOutcome.Success(
                    AiPlaylistGenerationResult(
                        prompt = cleanPrompt,
                        filter = enforcedFilter,
                        matches = matches,
                        effectiveTier = effectiveTier,
                        quotaStatus = status,
                        emptyCatalogMatch = matches.isEmpty() || serverResponse.emptyCatalogMatch && matches.isEmpty()
                    )
                )
            }

            is ServerCallResult.QuotaExceeded -> {
                if (serverResponse.dateKey.isNotBlank()) {
                    tierConfigAndQuotaRepository.syncAiPlaylistUsageFromServer(
                        uid = activeUser.uid,
                        dateKey = serverResponse.dateKey,
                        usedToday = serverResponse.usedToday
                    )
                }
                val baseConfig = tierConfigAndQuotaRepository.currentConfig()
                val effectiveConfig = if (serverResponse.dailyLimit <= 0 && effectiveTier != ListeningTier.PREMIUM) {
                    baseConfig.copy(freeDailyAiPlaylistLimit = 0)
                } else {
                    baseConfig
                }
                val checked = PermissionChecker.check(
                    user = activeUser,
                    permission = AppPermission.GENERATE_AI_PLAYLIST,
                    config = effectiveConfig,
                    usage = tierConfigAndQuotaRepository.currentUsage()
                ) as? PermissionCheckResult.Denied
                val denied = (checked ?: PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.DAILY_QUOTA_EXCEEDED,
                    message = serverResponse.message.ifBlank {
                        appLocaleManager.getString(R.string.ai_playlist_err_quota_reached)
                    },
                    quotaStatus = QuotaStatus(
                        type = QuotaType.AI_PLAYLIST,
                        usedToday = serverResponse.usedToday,
                        dailyLimit = serverResponse.dailyLimit,
                        dateKey = serverResponse.dateKey.ifBlank {
                            ntu.ntth.grandsoniq.core.auth.DailyQuotaUsage.currentUtcDateKey()
                        }
                    ),
                    allowUpgradeAction = effectiveTier != ListeningTier.PREMIUM
                )).let { result ->
                    if (effectiveTier == ListeningTier.PREMIUM &&
                        result.reason == PermissionDenialReason.DAILY_QUOTA_EXCEEDED
                    ) {
                        result.copy(allowUpgradeAction = false)
                    } else {
                        result
                    }
                }
                val localized = denied.localizedWith(appLocaleManager)
                accessControlManager.reportDenial(localized)
                AiPlaylistOutcome.Denied(localized)
            }

            is ServerCallResult.Locked -> {
                val denied = PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.ACCOUNT_LOCKED,
                    message = serverResponse.message.ifBlank {
                        appLocaleManager.getString(R.string.denial_msg_account_locked, "")
                    },
                    messageRes = R.string.denial_msg_account_locked,
                    messageArgs = listOf("")
                ).localizedWith(appLocaleManager)
                accessControlManager.reportDenial(denied)
                AiPlaylistOutcome.Denied(denied)
            }

            is ServerCallResult.Unauthenticated -> {
                val denied = PermissionCheckResult.Denied(
                    reason = PermissionDenialReason.UNAUTHENTICATED_GUEST,
                    message = appLocaleManager.getString(R.string.denial_msg_quota_guest_ai),
                    messageRes = R.string.denial_msg_quota_guest_ai
                ).localizedWith(appLocaleManager)
                accessControlManager.reportDenial(denied)
                AiPlaylistOutcome.Denied(denied)
            }

            is ServerCallResult.Failed -> {
                AiPlaylistOutcome.Error(
                    message = serverResponse.message.ifBlank {
                        appLocaleManager.getString(R.string.ai_playlist_err_server)
                    }
                )
            }
        }
    }

    override suspend fun refilterCachedCatalog(
        filter: AiPlaylistFilterSpec,
        playableOnlyForFreeTier: Boolean
    ): List<AiMatchedSong> = withContext(Dispatchers.IO) {
        val effectiveTier = PermissionChecker.resolveEffectiveTier(accessControlManager.currentUser.value)
        val filterPlayableOnly = playableOnlyForFreeTier && effectiveTier != ListeningTier.PREMIUM
        val catalog = loadPlayableCatalogSongs()
        AiPlaylistCandidateMatcher.match(
            catalogSongs = catalog,
            filter = filter,
            playableOnlyForFreeTier = filterPlayableOnly
        )
    }

    override suspend fun savePlaylist(
        name: String,
        prompt: String,
        songs: List<Song>,
        isPublic: Boolean
    ): Result<Playlist> {
        val cleanName = name.trim().ifBlank {
            appLocaleManager.getString(R.string.ai_playlist_default_name)
        }
        val cleanPrompt = prompt.trim()
        val desc = if (cleanPrompt.isNotBlank()) {
            appLocaleManager.getString(R.string.ai_playlist_saved_description, cleanPrompt)
        } else {
            ""
        }
        val fallbackCover = songs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl.orEmpty()
        return playerRepository.createPlaylistFromQueue(
            name = cleanName,
            description = desc,
            isPublic = isPublic,
            songIds = songs.map { it.id },
            fallbackCoverUrl = fallbackCover
        )
    }

    private suspend fun callVercelAiPlaylistApi(
        prompt: String,
        uid: String
    ): ServerCallResult {
        val baseUrl = BuildConfig.AI_PLAYLIST_BASE_URL.trim().trimEnd('/')
        if (baseUrl.isBlank()) {
            return ServerCallResult.Failed(appLocaleManager.getString(R.string.ai_playlist_err_server))
        }
        val endpoint = "$baseUrl/api/ai-playlist"
        val bodyJson = JSONObject().put("prompt", prompt).toString()

        repeat(2) { attempt ->
            val currentUser = auth.currentUser?.takeIf { it.uid == uid }
                ?: return ServerCallResult.Unauthenticated
            val token = runCatching {
                currentUser.getIdToken(attempt > 0).await().token
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: return ServerCallResult.Unauthenticated

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val statusCode = response.code
                val responseBody = response.body?.string().orEmpty()
                if (statusCode == 401) {
                    if (attempt == 0) return@use
                    return ServerCallResult.Unauthenticated
                }
                return parseServerResponse(statusCode, responseBody)
            }
        }
        return ServerCallResult.Unauthenticated
    }

    private fun parseServerResponse(statusCode: Int, body: String): ServerCallResult {
        val root = runCatching {
            JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject
        }.getOrNull()

        val code = root?.optString("code").orEmpty()
        val message = root?.optString("message").orEmpty()

        return when (statusCode) {
            200 -> {
                val filterObj = root?.getAsJsonObject("filter")
                    ?: return ServerCallResult.Failed(appLocaleManager.getString(R.string.ai_playlist_err_server))
                ServerCallResult.Success(
                    filter = parseFilterSpec(filterObj),
                    emptyCatalogMatch = root.optBoolean("emptyCatalogMatch", false),
                    quotaConsumed = root.optBoolean("quotaConsumed", false),
                    dateKey = root.optString("dateKey"),
                    usedToday = root.optInt("usedToday", 0),
                    dailyLimit = root.optInt("dailyLimit", 2)
                )
            }
            401 -> ServerCallResult.Unauthenticated
            403 -> ServerCallResult.Locked(message)
            429 -> ServerCallResult.QuotaExceeded(
                dateKey = root?.optString("dateKey").orEmpty(),
                usedToday = root?.optInt("usedToday", 0) ?: 0,
                dailyLimit = root?.optInt("dailyLimit", 2) ?: 2,
                message = message
            )
            else -> {
                val localizedServerError = appLocaleManager.getString(R.string.ai_playlist_err_server)
                ServerCallResult.Failed(
                    if (statusCode >= 500 || code == "AI_SERVICE_ERROR") {
                        localizedServerError
                    } else {
                        message.ifBlank { localizedServerError }
                    }
                )
            }
        }
    }

    private fun parseFilterSpec(obj: JsonObject): AiPlaylistFilterSpec {
        fun JsonObject.strList(key: String): List<String> =
            get(key)?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { el ->
                    el.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                        ?.asString?.trim()?.takeIf { it.isNotBlank() }
                }.orEmpty()

        fun JsonObject.optNullableInt(key: String): Int? =
            get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
                ?.let { runCatching { it.asInt }.getOrNull() }

        return AiPlaylistFilterSpec(
            suggestedTitle = obj.optString("suggestedTitle"),
            suggestedDescription = obj.optString("suggestedDescription"),
            includeGenres = obj.strList("includeGenres"),
            excludeGenres = obj.strList("excludeGenres"),
            includeMoods = obj.strList("includeMoods"),
            excludeMoods = obj.strList("excludeMoods"),
            bpmMin = obj.optNullableInt("bpmMin"),
            bpmMax = obj.optNullableInt("bpmMax"),
            includeKeywords = obj.strList("includeKeywords"),
            excludeKeywords = obj.strList("excludeKeywords"),
            includeArtistNames = obj.strList("includeArtistNames"),
            excludeArtistNames = obj.strList("excludeArtistNames"),
            targetCount = (obj.optNullableInt("targetCount") ?: 12).coerceIn(5, 25)
        )
    }

    private suspend fun loadPlayableCatalogSongs(): List<Song> {
        val now = System.currentTimeMillis()
        if (memoryCatalogSongs.isNotEmpty() && now - memoryCatalogLoadedAtMs < CATALOG_CACHE_TTL_MS) {
            return memoryCatalogSongs
        }

        val cachedPlayable = runCatching {
            catalogCacheStore.readSongsIfFresh(CatalogCacheStore.KEY_AI_CATALOG_SONGS, CATALOG_CACHE_TTL_MS)
                ?: catalogCacheStore.readSongsIfFresh(
                    CatalogCacheStore.KEY_APPROVED_CATALOG_SONGS,
                    CATALOG_CACHE_TTL_MS
                )
        }.getOrNull()?.filterPlayableApproved().orEmpty()
        if (cachedPlayable.isNotEmpty()) {
            memoryCatalogSongs = cachedPlayable
            memoryCatalogLoadedAtMs = now
            return cachedPlayable
        }

        val remoteSongs = runCatching {
            val rawDocs = firestore.collection(Collections.SONGS)
                .whereEqualTo(SongFields.MODERATION_STATUS, ModerationKeys.APPROVED)
                .limit(200)
                .get()
                .await()
                .documents
                .mapNotNull { it.toSongSafe() }
            catalogHydrator.hydrateSongs(rawDocs, includeUnapproved = false)
                .filterPlayableApproved()
        }.getOrDefault(emptyList())

        if (remoteSongs.isNotEmpty()) {
            memoryCatalogSongs = remoteSongs
            memoryCatalogLoadedAtMs = now
            runCatching { catalogCacheStore.saveSongs(CatalogCacheStore.KEY_AI_CATALOG_SONGS, remoteSongs, now) }
            return remoteSongs
        }

        // Dự phòng đọc cache cục bộ Room khi Firestore mất mạng hoặc chạm hạn mức đọc ngày
        val fallbackPool = buildList {
            runCatching { addAll(catalogCacheStore.readSongs(CatalogCacheStore.KEY_AI_CATALOG_SONGS)) }
            runCatching { addAll(catalogCacheStore.readSongs(CatalogCacheStore.KEY_APPROVED_CATALOG_SONGS)) }
            runCatching { addAll(catalogCacheStore.readSongs(CatalogCacheStore.KEY_HOME_SONGS)) }
            runCatching { addAll(catalogCacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_CHART)) }
            runCatching { addAll(catalogCacheStore.readSongs(CatalogCacheStore.KEY_DISCOVER_RELEASES)) }
        }.filterPlayableApproved()

        if (fallbackPool.isNotEmpty()) {
            memoryCatalogSongs = fallbackPool
            memoryCatalogLoadedAtMs = now
        }
        return fallbackPool
    }

    private fun List<Song>.filterPlayableApproved(): List<Song> =
        filter { it.id.isNotBlank() && it.isPubliclyApproved && it.resolveAudioUrl().isNotBlank() }
            .distinctBy { it.id }

    private fun JsonObject.optString(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString?.trim().orEmpty()

    private fun JsonObject.optInt(key: String, default: Int): Int =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?.let { runCatching { it.asInt }.getOrNull() }
            ?: default

    private fun JsonObject.optBoolean(key: String, default: Boolean): Boolean =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }
            ?.let { runCatching { it.asBoolean }.getOrNull() }
            ?: default

    private sealed interface ServerCallResult {
        data class Success(
            val filter: AiPlaylistFilterSpec,
            val emptyCatalogMatch: Boolean,
            val quotaConsumed: Boolean,
            val dateKey: String,
            val usedToday: Int,
            val dailyLimit: Int
        ) : ServerCallResult

        data class QuotaExceeded(
            val dateKey: String,
            val usedToday: Int,
            val dailyLimit: Int,
            val message: String
        ) : ServerCallResult

        data class Locked(val message: String) : ServerCallResult
        data object Unauthenticated : ServerCallResult
        data class Failed(val message: String) : ServerCallResult
    }

    private companion object {
        const val MIN_PROMPT_LENGTH = 3
        const val CATALOG_CACHE_TTL_MS = 15 * 60 * 1000L
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
