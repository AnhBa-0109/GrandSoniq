package ntu.ntth.grandsoniq.core.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import ntu.ntth.grandsoniq.BuildConfig
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.auth.AdminRole
import ntu.ntth.grandsoniq.core.auth.PermissionChecker
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.User
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Chuẩn hóa cấu trúc thư mục media dùng chung trên Cloudinary cho toàn hệ thống.
 */
object CloudinaryMediaFolders {
    const val AVATARS_USERS = "grandsoniq/avatars/users"
    const val AVATARS_ARTISTS = "grandsoniq/avatars/artists"
    const val AVATARS_PUBLISHERS = "grandsoniq/avatars/publishers"
    const val AVATARS_EDITORS = "grandsoniq/avatars/editors"
    const val AVATARS_ADMINS = "grandsoniq/avatars/admins"
    const val ARTIST_COVERS = "grandsoniq/artists/covers"
    const val CATALOG_COVERS = "grandsoniq/catalog/covers"
    const val PLAYLIST_COVERS = "grandsoniq/playlists"
    const val BANNERS = "grandsoniq/banners"
    const val BANNER_ATTACHMENTS = "grandsoniq/banners/attachments"
    const val AUDIO_TRACKS = "grandsoniq/songs"
    const val CANVAS_VIDEOS = "grandsoniq/canvas_videos"
}

/**
 * Phân nhóm thư mục và tiền tố tệp avatar/logo chuẩn trên Cloudinary theo vai trò.
 */
enum class AvatarScope(val folder: String, val filePrefix: String) {
    USER(CloudinaryMediaFolders.AVATARS_USERS, "user"),
    ARTIST(CloudinaryMediaFolders.AVATARS_ARTISTS, "artist"),
    PUBLISHER(CloudinaryMediaFolders.AVATARS_PUBLISHERS, "publisher"),
    EDITOR(CloudinaryMediaFolders.AVATARS_EDITORS, "editor"),
    ADMIN(CloudinaryMediaFolders.AVATARS_ADMINS, "admin");

    companion object {
        fun forUser(user: User?): AvatarScope = when (PermissionChecker.summarize(user).highestPriorityRole) {
            AdminRole.ADMIN -> ADMIN
            AdminRole.EDITOR -> EDITOR
            AdminRole.PUBLISHER -> PUBLISHER
            AdminRole.ARTIST -> ARTIST
            null -> USER
        }

        fun forAccountType(roleType: String): AvatarScope = when (roleType.trim().lowercase()) {
            "admin" -> ADMIN
            "editor" -> EDITOR
            "publisher" -> PUBLISHER
            "artist" -> ARTIST
            else -> USER
        }
    }
}

/**
 * Kết quả tải tệp âm thanh lên Cloudinary kèm thời lượng thực tế (`durationMs`) trích xuất từ file.
 */
data class UploadedAudioMedia(
    val url: String,
    val durationMs: Long,
    val displayName: String
)

data class UploadedVideoMedia(
    val url: String,
    val durationMs: Long,
    val displayName: String
)

data class UploadedAttachmentMedia(
    val url: String,
    val displayName: String,
    val mimeType: String
)

/**
 * Dịch vụ upload ảnh & file nhạc dùng chung lên Cloudinary qua HTTPS Multipart API (unsigned upload preset),
 * nén & thu nhỏ ảnh an toàn trên thiết bị trước khi gửi.
 */
@Singleton
class CloudinaryImageUploader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val networkMonitor: NetworkMonitor,
    private val appLocaleManager: AppLocaleManager
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(300, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(360, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun uploadPlaylistCover(imageUri: Uri, playlistId: String): Result<String> =
        uploadImage(
            imageUri = imageUri,
            folder = PLAYLIST_COVERS_FOLDER,
            fileName = "playlist_${playlistId.ifBlank { "cover" }}_${System.currentTimeMillis()}.jpg"
        )

    /**
     * Upload avatar/logo chuẩn hóa trên Cloudinary cho mọi vai trò (User, Artist, Publisher, Editor, Admin):
     * - Đặt đúng thư mục `grandsoniq/avatars/{role}`
     * - Đặt tên tệp theo `{role}_{sanitizedOwnerId}_{timestamp}.jpg`
     * - Tự cắt vuông ở tâm nếu caller chưa truyền `crop` và thu gọn tối đa 512px
     */
    suspend fun uploadAvatar(
        imageUri: Uri,
        scope: AvatarScope,
        ownerId: String = "",
        crop: Rect? = null,
        maxDimensionPx: Int = MAX_AVATAR_DIMENSION_PX
    ): Result<String> = uploadImageInternal(
        imageUri = imageUri,
        folder = scope.folder,
        fileName = buildAvatarFileName(scope, ownerId),
        crop = crop,
        maxDimensionPx = maxDimensionPx,
        centerSquareCrop = crop == null
    )

    suspend fun uploadImage(
        imageUri: Uri,
        folder: String,
        fileName: String = "image_${System.currentTimeMillis()}.jpg",
        crop: Rect? = null
    ): Result<String> = uploadImageInternal(
        imageUri = imageUri,
        folder = folder,
        fileName = fileName,
        crop = crop,
        maxDimensionPx = MAX_COVER_DIMENSION_PX,
        centerSquareCrop = false
    )

    private suspend fun uploadImageInternal(
        imageUri: Uri,
        folder: String,
        fileName: String,
        crop: Rect?,
        maxDimensionPx: Int,
        centerSquareCrop: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!networkMonitor.currentStatus().isOnline) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_offline))
                )
            }

            val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
            val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
            if (cloudName.isBlank() || uploadPreset.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_not_configured))
                )
            }

            val jpegBytes = prepareCompressedJpeg(
                uri = imageUri,
                crop = crop,
                maxDimensionPx = maxDimensionPx,
                centerSquareCrop = centerSquareCrop
            )
                ?: return@withContext Result.failure(
                    IllegalArgumentException(appLocaleManager.getString(R.string.cloudinary_err_unreadable))
                )

            if (jpegBytes.size > MAX_UPLOAD_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException(appLocaleManager.getString(R.string.cloudinary_err_too_large))
                )
            }

            val endpoint = "https://api.cloudinary.com/v1_1/$cloudName/image/upload"
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", folder)
                .addFormDataPart(
                    "file",
                    fileName,
                    jpegBytes.toRequestBody("image/jpeg".toMediaType())
                )
                .build()

            val request = Request.Builder()
                .url(endpoint)
                .post(requestBody)
                .build()

            val (statusCode, responseBody) = executeRequest(request)
            parseCloudinaryUploadResponse(
                statusCode = statusCode,
                body = responseBody,
                uploadPreset = uploadPreset,
                invalidResponseMessage = appLocaleManager.getString(R.string.cloudinary_err_invalid_response),
                presetMissingMessage = appLocaleManager.getString(R.string.cloudinary_err_preset, uploadPreset),
                failedReasonProvider = { reason -> appLocaleManager.getString(R.string.cloudinary_err_failed_reason, reason) },
                failedCodeMessage = appLocaleManager.getString(R.string.cloudinary_err_failed_code, statusCode)
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val onlineNow = networkMonitor.currentStatus().isOnline
            val message = if (error is IOException || NetworkErrorMapper.isNetworkUnavailable(error)) {
                NetworkErrorMapper.toFriendlyMessage(error, onlineNow, appLocaleManager)
            } else {
                error.localizedMessage ?: appLocaleManager.getString(R.string.cloudinary_err_generic)
            }
            Result.failure(IllegalStateException(message, error))
        }
    }

    /**
     * Upload tệp âm thanh (`.mp3`, `.m4a`, `.wav`, `.flac`, ...) lên Cloudinary qua endpoint `/video/upload`
     * và tự trích xuất thời lượng thực tế (`durationMs`) bằng [MediaMetadataRetriever].
     */
    suspend fun uploadAudio(
        audioUri: Uri,
        folder: String = AUDIO_TRACKS_FOLDER
    ): Result<UploadedAudioMedia> = withContext(Dispatchers.IO) {
        try {
            if (!networkMonitor.currentStatus().isOnline) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_offline))
                )
            }

            val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
            val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
            if (cloudName.isBlank() || uploadPreset.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_not_configured))
                )
            }

            val resolver = context.contentResolver
            val displayName = resolveDisplayName(audioUri) ?: "track_${System.currentTimeMillis()}.mp3"
            val ext = displayName.substringAfterLast('.', "mp3").lowercase().takeIf { it.isNotBlank() } ?: "mp3"
            val rawMime = resolver.getType(audioUri)?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            val mimeType = rawMime.takeIf { it.startsWith("audio/") } ?: audioMimeTypeForExtension(ext)
            val mediaType = runCatching { mimeType.toMediaType() }
                .getOrElse { "audio/mpeg".toMediaType() }
            val tempFile = copyUriToTempFile(
                uri = audioUri,
                prefix = "gs_audio_",
                suffix = ".$ext",
                maxBytes = MAX_AUDIO_UPLOAD_BYTES.toLong(),
                tooLargeDetailProvider = { sizeMb, maxMb ->
                    appLocaleManager.getString(R.string.cloudinary_err_audio_too_large_detail, sizeMb, maxMb)
                },
                unreadableMessageRes = R.string.cloudinary_err_audio_unreadable
            ).getOrElse { return@withContext Result.failure(it) }

            try {
                val durationMs = extractAudioDurationMs(tempFile, audioUri)
                val endpoint = "https://api.cloudinary.com/v1_1/$cloudName/video/upload"
                val requestBody = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("upload_preset", uploadPreset)
                    .addFormDataPart("folder", folder)
                    .addFormDataPart(
                        "file",
                        displayName,
                        tempFile.asRequestBody(mediaType)
                    )
                    .build()

                val request = Request.Builder()
                    .url(endpoint)
                    .post(requestBody)
                    .build()

                val (statusCode, responseBody) = executeRequest(request)
                val urlResult = parseCloudinaryUploadResponse(
                    statusCode = statusCode,
                    body = responseBody,
                    uploadPreset = uploadPreset,
                    invalidResponseMessage = appLocaleManager.getString(R.string.cloudinary_err_invalid_response),
                    presetMissingMessage = appLocaleManager.getString(R.string.cloudinary_err_preset, uploadPreset),
                    failedReasonProvider = { reason -> appLocaleManager.getString(R.string.cloudinary_err_failed_reason, reason) },
                    failedCodeMessage = appLocaleManager.getString(R.string.cloudinary_err_failed_code, statusCode)
                )
                urlResult.map { url ->
                    UploadedAudioMedia(url = url, durationMs = durationMs, displayName = displayName)
                }
            } finally {
                runCatching { tempFile.delete() }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val onlineNow = networkMonitor.currentStatus().isOnline
            val message = if (error is IOException || NetworkErrorMapper.isNetworkUnavailable(error)) {
                NetworkErrorMapper.toFriendlyMessage(error, onlineNow, appLocaleManager)
            } else {
                error.localizedMessage ?: appLocaleManager.getString(R.string.cloudinary_err_generic)
            }
            Result.failure(IllegalStateException(message, error))
        }
    }

    /**
     * Upload video ngắn (Canvas) định dạng MP4/MOV/WebM (tối đa 25 MB và <= 30 giây) lên Cloudinary `/video/upload`.
     */
    suspend fun uploadShortVideo(
        videoUri: Uri,
        folder: String = CANVAS_VIDEOS_FOLDER
    ): Result<UploadedVideoMedia> = withContext(Dispatchers.IO) {
        try {
            if (!networkMonitor.currentStatus().isOnline) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_offline))
                )
            }

            val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
            val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
            if (cloudName.isBlank() || uploadPreset.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_not_configured))
                )
            }

            val resolver = context.contentResolver
            val displayName = resolveDisplayName(videoUri) ?: "canvas_${System.currentTimeMillis()}.mp4"
            val detectedMime = resolver.getType(videoUri)?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val isSupportedFormat = detectedMime in SUPPORTED_VIDEO_MIME_TYPES ||
                detectedMime.startsWith("video/") ||
                ext in SUPPORTED_VIDEO_EXTENSIONS
            if (!isSupportedFormat) {
                val formatLabel = listOf(ext.takeIf { it.isNotBlank() }?.let { ".$it" }, detectedMime.takeIf { it.isNotBlank() })
                    .filterNotNull()
                    .joinToString(" / ")
                    .ifBlank { "?" }
                return@withContext Result.failure(
                    IllegalArgumentException(appLocaleManager.getString(R.string.cloudinary_err_video_format_detail, formatLabel))
                )
            }

            val mimeType = detectedMime.takeIf { it in SUPPORTED_VIDEO_MIME_TYPES || it.startsWith("video/") }
                ?: videoMimeTypeForExtension(ext)
            val videoExt = ext.takeIf { it in SUPPORTED_VIDEO_EXTENSIONS }
                ?: videoExtensionForMimeType(mimeType)
            val mediaType = runCatching { mimeType.toMediaType() }
                .getOrElse { "video/mp4".toMediaType() }
            val tempFile = copyUriToTempFile(
                uri = videoUri,
                prefix = "gs_video_",
                suffix = ".$videoExt",
                maxBytes = MAX_SHORT_VIDEO_BYTES.toLong(),
                tooLargeDetailProvider = { sizeMb, maxMb ->
                    appLocaleManager.getString(R.string.cloudinary_err_video_too_large_detail, sizeMb, maxMb)
                },
                unreadableMessageRes = R.string.cloudinary_err_video_unreadable
            ).getOrElse { return@withContext Result.failure(it) }

            try {
                val durationMs = extractMediaDurationMs(tempFile, videoUri, fallbackMs = 0L)
                if (durationMs > MAX_SHORT_VIDEO_DURATION_MS) {
                    val actualSec = ((durationMs + 500L) / 1000L).coerceAtLeast(31L)
                    return@withContext Result.failure(
                        IllegalArgumentException(appLocaleManager.getString(R.string.cloudinary_err_video_too_long_detail, actualSec))
                    )
                }

                val endpoint = "https://api.cloudinary.com/v1_1/$cloudName/video/upload"
                val requestBody = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("upload_preset", uploadPreset)
                    .addFormDataPart("folder", folder)
                    .addFormDataPart(
                        "file",
                        displayName,
                        tempFile.asRequestBody(mediaType)
                    )
                    .build()

                val request = Request.Builder()
                    .url(endpoint)
                    .post(requestBody)
                    .build()

                val (statusCode, responseBody) = executeRequest(request)
                val urlResult = parseCloudinaryUploadResponse(
                    statusCode = statusCode,
                    body = responseBody,
                    uploadPreset = uploadPreset,
                    invalidResponseMessage = appLocaleManager.getString(R.string.cloudinary_err_invalid_response),
                    presetMissingMessage = appLocaleManager.getString(R.string.cloudinary_err_preset, uploadPreset),
                    failedReasonProvider = { reason -> appLocaleManager.getString(R.string.cloudinary_err_failed_reason, reason) },
                    failedCodeMessage = appLocaleManager.getString(R.string.cloudinary_err_failed_code, statusCode)
                )
                urlResult.map { url ->
                    UploadedVideoMedia(url = url, durationMs = durationMs, displayName = displayName)
                }
            } finally {
                runCatching { tempFile.delete() }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val onlineNow = networkMonitor.currentStatus().isOnline
            val message = if (error is IOException || NetworkErrorMapper.isNetworkUnavailable(error)) {
                NetworkErrorMapper.toFriendlyMessage(error, onlineNow, appLocaleManager)
            } else {
                error.localizedMessage ?: appLocaleManager.getString(R.string.cloudinary_err_generic)
            }
            Result.failure(IllegalStateException(message, error))
        }
    }

    suspend fun uploadBannerAttachment(
        fileUri: Uri,
        folder: String = CloudinaryMediaFolders.BANNER_ATTACHMENTS
    ): Result<UploadedAttachmentMedia> = withContext(Dispatchers.IO) {
        try {
            if (!networkMonitor.currentStatus().isOnline) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_offline))
                )
            }
            val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
            val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
            if (cloudName.isBlank() || uploadPreset.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(appLocaleManager.getString(R.string.cloudinary_err_not_configured))
                )
            }
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(fileUri) ?: "attachment_${System.currentTimeMillis()}"
            val detectedMime = resolver.getType(fileUri)?.substringBefore(';')?.trim()?.lowercase()
                .orEmpty()
                .ifBlank { "application/octet-stream" }
            val ext = displayName.substringAfterLast('.', "").lowercase()
                .takeIf { it.isNotBlank() && it.length <= 6 } ?: "bin"
            val mediaType = runCatching { detectedMime.toMediaType() }
                .getOrElse { "application/octet-stream".toMediaType() }
            val tempFile = copyUriToTempFile(
                uri = fileUri,
                prefix = "gs_att_",
                suffix = ".$ext",
                maxBytes = 20L * 1024L * 1024L,
                tooLargeDetailProvider = { sizeMb, maxMb ->
                    appLocaleManager.getString(R.string.cloudinary_err_video_too_large_detail, sizeMb, maxMb)
                },
                unreadableMessageRes = R.string.cloudinary_err_generic
            ).getOrElse { return@withContext Result.failure(it) }
            try {
                val isPdf = detectedMime == "application/pdf" || ext == "pdf"
                val resourcePath = if (detectedMime.startsWith("image/")) "image" else "raw"
                val endpoint = "https://api.cloudinary.com/v1_1/$cloudName/$resourcePath/upload"
                val requestBody = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("upload_preset", uploadPreset)
                    .addFormDataPart("folder", folder)
                    .addFormDataPart("file", displayName, tempFile.asRequestBody(mediaType))
                    .build()
                val request = Request.Builder().url(endpoint).post(requestBody).build()
                val (statusCode, responseBody) = executeRequest(request)
                val uploadedResult = parseCloudinaryUploadResponse(
                    statusCode = statusCode,
                    body = responseBody,
                    uploadPreset = uploadPreset,
                    invalidResponseMessage = appLocaleManager.getString(R.string.cloudinary_err_invalid_response),
                    presetMissingMessage = appLocaleManager.getString(R.string.cloudinary_err_preset, uploadPreset),
                    failedReasonProvider = { reason -> appLocaleManager.getString(R.string.cloudinary_err_failed_reason, reason) },
                    failedCodeMessage = appLocaleManager.getString(R.string.cloudinary_err_failed_code, statusCode)
                )
                val rawUrl = uploadedResult.getOrElse { return@withContext Result.failure(it) }

                // Cloudinary free plans block delivery of raw/image PDFs with HTTP 401/403 unless
                // "Allow delivery of PDF and ZIP files" is enabled in Console → Settings → Security.
                // Probe immediately and fall back to a stitched high-res JPEG so the banner stays readable.
                if (isPdf && isBlockedByHost(rawUrl)) {
                    val renderedJpeg = renderPdfToStitchedJpeg(tempFile)
                    if (renderedJpeg != null) {
                        try {
                            val jpegName = displayName.substringBeforeLast('.', displayName) + ".jpg"
                            val imageEndpoint = "https://api.cloudinary.com/v1_1/$cloudName/image/upload"
                            val imageBody = MultipartBody.Builder()
                                .setType(MultipartBody.FORM)
                                .addFormDataPart("upload_preset", uploadPreset)
                                .addFormDataPart("folder", folder)
                                .addFormDataPart("file", jpegName, renderedJpeg.asRequestBody("image/jpeg".toMediaType()))
                                .build()
                            val (imgStatus, imgResponse) = executeRequest(
                                Request.Builder().url(imageEndpoint).post(imageBody).build()
                            )
                            val imageUrl = parseCloudinaryUploadResponse(
                                statusCode = imgStatus,
                                body = imgResponse,
                                uploadPreset = uploadPreset,
                                invalidResponseMessage = appLocaleManager.getString(R.string.cloudinary_err_invalid_response),
                                presetMissingMessage = appLocaleManager.getString(R.string.cloudinary_err_preset, uploadPreset),
                                failedReasonProvider = { reason -> appLocaleManager.getString(R.string.cloudinary_err_failed_reason, reason) },
                                failedCodeMessage = appLocaleManager.getString(R.string.cloudinary_err_failed_code, imgStatus)
                            ).getOrNull()
                            if (!imageUrl.isNullOrBlank()) {
                                return@withContext Result.success(
                                    UploadedAttachmentMedia(
                                        url = imageUrl,
                                        displayName = displayName,
                                        mimeType = "image/jpeg"
                                    )
                                )
                            }
                        } finally {
                            runCatching { renderedJpeg.delete() }
                        }
                    }
                }

                Result.success(
                    UploadedAttachmentMedia(
                        url = rawUrl,
                        displayName = displayName,
                        mimeType = detectedMime
                    )
                )
            } finally {
                runCatching { tempFile.delete() }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val onlineNow = networkMonitor.currentStatus().isOnline
            val message = if (error is IOException || NetworkErrorMapper.isNetworkUnavailable(error)) {
                NetworkErrorMapper.toFriendlyMessage(error, onlineNow, appLocaleManager)
            } else {
                error.localizedMessage ?: appLocaleManager.getString(R.string.cloudinary_err_generic)
            }
            Result.failure(IllegalStateException(message, error))
        }
    }

    private fun isBlockedByHost(url: String): Boolean = runCatching {
        val probeReq = Request.Builder().url(url).head().build()
        client.newCall(probeReq).execute().use { resp ->
            resp.code == 401 || resp.code == 403
        }
    }.getOrDefault(false)

    private fun renderPdfToStitchedJpeg(pdfFile: File): File? {
        val maxPages = 10
        val targetWidth = 1080
        val gapPx = 12
        val maxTotalHeight = 12_000
        var descriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val renderedPages = mutableListOf<Bitmap>()
        return runCatching {
            descriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(descriptor!!)
            val pageCount = renderer!!.pageCount.coerceAtMost(maxPages)
            if (pageCount <= 0) return@runCatching null
            var totalHeight = 0
            for (i in 0 until pageCount) {
                val page = renderer!!.openPage(i)
                try {
                    val safeW = page.width.coerceAtLeast(1)
                    val safeH = page.height.coerceAtLeast(1)
                    val scale = targetWidth.toFloat() / safeW.toFloat()
                    val pageH = (safeH * scale).roundToInt().coerceAtLeast(1)
                    if (renderedPages.isNotEmpty() && totalHeight + gapPx + pageH > maxTotalHeight) {
                        break
                    }
                    val pageBitmap = Bitmap.createBitmap(targetWidth, pageH, Bitmap.Config.ARGB_8888)
                    pageBitmap.eraseColor(AndroidColor.WHITE)
                    page.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    if (renderedPages.isNotEmpty()) totalHeight += gapPx
                    totalHeight += pageH
                    renderedPages.add(pageBitmap)
                } finally {
                    page.close()
                }
            }
            if (renderedPages.isEmpty() || totalHeight <= 0) return@runCatching null
            val stitched = Bitmap.createBitmap(targetWidth, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(stitched)
            canvas.drawColor(AndroidColor.rgb(235, 235, 240))
            var y = 0f
            renderedPages.forEachIndexed { idx, bmp ->
                if (idx > 0) y += gapPx
                canvas.drawBitmap(bmp, 0f, y, null)
                y += bmp.height
            }
            val outFile = File.createTempFile("gs_pdf_img_", ".jpg", context.cacheDir)
            FileOutputStream(outFile).use { fos ->
                stitched.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            stitched.recycle()
            outFile
        }.getOrNull().also {
            renderedPages.forEach { bmp -> runCatching { if (!bmp.isRecycled) bmp.recycle() } }
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
            } else {
                null
            }
        }
    }.getOrNull()

    private fun resolveDeclaredSizeBytes(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx).takeIf { it > 0L } else null
            } else {
                null
            }
        }
    }.getOrNull()

    private fun formatSizeMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f", mb)
    }

    private fun copyUriToTempFile(
        uri: Uri,
        prefix: String,
        suffix: String,
        maxBytes: Long,
        tooLargeDetailProvider: (actualMb: String, maxMb: String) -> String,
        unreadableMessageRes: Int
    ): Result<File> {
        val maxMb = (maxBytes / (1024L * 1024L)).toString()
        val declaredSize = resolveDeclaredSizeBytes(uri)
        if (declaredSize != null && declaredSize > maxBytes) {
            return Result.failure(
                IllegalArgumentException(tooLargeDetailProvider(formatSizeMb(declaredSize), maxMb))
            )
        }
        var tempFile: File? = null
        return try {
            val safeSuffix = suffix.replace(Regex("[^a-zA-Z0-9.]"), "").ifBlank { ".tmp" }
            tempFile = File.createTempFile(prefix, safeSuffix, context.cacheDir)
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: run {
                    tempFile.delete()
                    return Result.failure(IllegalArgumentException(appLocaleManager.getString(unreadableMessageRes)))
                }
            var total = 0L
            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val chunk = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            tempFile.delete()
                            return Result.failure(
                                IllegalArgumentException(tooLargeDetailProvider(formatSizeMb(total), maxMb))
                            )
                        }
                        output.write(chunk, 0, read)
                    }
                    output.flush()
                }
            }
            if (total <= 0L) {
                tempFile.delete()
                Result.failure(IllegalArgumentException(appLocaleManager.getString(unreadableMessageRes)))
            } else {
                Result.success(tempFile)
            }
        } catch (error: Throwable) {
            runCatching { tempFile?.delete() }
            val detail = error.localizedMessage?.takeIf { it.isNotBlank() }
            val base = appLocaleManager.getString(unreadableMessageRes)
            Result.failure(
                IllegalArgumentException(
                    if (detail != null && error !is SecurityException) "$base ($detail)" else base,
                    error
                )
            )
        }
    }

    private fun extractAudioDurationMs(tempFile: File, @Suppress("UNUSED_PARAMETER") fallbackUri: Uri): Long =
        extractMediaDurationMs(tempFile, fallbackUri, fallbackMs = DEFAULT_AUDIO_DURATION_MS)

    private fun extractMediaDurationMs(
        tempFile: File,
        @Suppress("UNUSED_PARAMETER") fallbackUri: Uri,
        fallbackMs: Long
    ): Long = try {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(tempFile.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?: fallbackMs
        } finally {
            runCatching { retriever.release() }
        }
    } catch (_: Throwable) {
        fallbackMs
    }

    internal suspend fun readLyricsFile(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_LYRICS_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException(appLocaleManager.getString(R.string.gov_err_lyrics_unreadable))
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(
                IllegalArgumentException(appLocaleManager.getString(R.string.gov_err_lyrics_unreadable))
            )

            val raw = decodeLyricsBytes(bytes).trim()
            if (raw.isBlank() || raw.contains('\u0000')) {
                return@withContext Result.failure(
                    IllegalArgumentException(appLocaleManager.getString(R.string.gov_err_lyrics_unreadable))
                )
            }
            Result.success(raw)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            Result.failure(
                IllegalArgumentException(appLocaleManager.getString(R.string.gov_err_lyrics_unreadable))
            )
        }
    }

    internal suspend fun loadCropPreview(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            decodeScaledBitmap(uri)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun prepareCompressedJpeg(
        uri: Uri,
        crop: Rect?,
        maxDimensionPx: Int = MAX_COVER_DIMENSION_PX,
        centerSquareCrop: Boolean = false
    ): ByteArray? {
        val original = decodeScaledBitmap(uri) ?: return null
        var bitmap = original
        return try {
            val effectiveCrop = crop ?: if (centerSquareCrop) {
                calculateCenterSquareCrop(original.width, original.height)
            } else {
                null
            }
            if (effectiveCrop != null) {
                if (effectiveCrop.isEmpty || !Rect(0, 0, original.width, original.height).contains(effectiveCrop)) {
                    return null
                }
                bitmap = Bitmap.createBitmap(
                    original,
                    effectiveCrop.left,
                    effectiveCrop.top,
                    effectiveCrop.width(),
                    effectiveCrop.height()
                )
            }
            val scaled = scaleDownIfNeeded(bitmap, maxDimensionPx)
            if (scaled !== bitmap) {
                if (bitmap !== original) bitmap.recycle()
                bitmap = scaled
            }
            val output = ByteArrayOutputStream()
            var quality = INITIAL_JPEG_QUALITY
            do {
                output.reset()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
                quality -= 10
            } while (output.size() > TARGET_MAX_BYTES && quality >= MIN_JPEG_QUALITY)
            output.toByteArray()
        } finally {
            if (bitmap !== original) bitmap.recycle()
            original.recycle()
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val (targetW, targetH) = calculateTargetDimensions(
                        width = info.size.width,
                        height = info.size.height,
                        maxDimensionPx = MAX_COVER_DIMENSION_PX
                    )
                    if (targetW > 0 && targetH > 0) {
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            }.getOrNull()
            if (decoded != null) {
                val scaled = scaleDownIfNeeded(decoded, MAX_COVER_DIMENSION_PX)
                if (scaled !== decoded) {
                    decoded.recycle()
                }
                return scaled
            }
        }

        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (rawBytes.isEmpty()) return null

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)

        val srcWidth = boundsOptions.outWidth
        val srcHeight = boundsOptions.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(srcWidth, srcHeight, MAX_COVER_DIMENSION_PX)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
            ?: return null

        val scaled = scaleDownIfNeeded(decoded, MAX_COVER_DIMENSION_PX)
        if (scaled !== decoded) {
            decoded.recycle()
        }
        return scaled
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimensionPx) return bitmap
        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    private suspend fun executeRequest(request: Request): Pair<Int, String> =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use { res ->
                            res.code to res.body?.string().orEmpty()
                        }
                        if (continuation.isActive) {
                            continuation.resume(result)
                        }
                    } catch (ioError: IOException) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(ioError)
                        }
                    }
                }
            })
        }

    companion object {
        private const val PLAYLIST_COVERS_FOLDER = CloudinaryMediaFolders.PLAYLIST_COVERS
        private const val AUDIO_TRACKS_FOLDER = CloudinaryMediaFolders.AUDIO_TRACKS
        private const val CANVAS_VIDEOS_FOLDER = CloudinaryMediaFolders.CANVAS_VIDEOS
        private const val MAX_AVATAR_DIMENSION_PX = 512
        private const val MAX_COVER_DIMENSION_PX = 1280
        private const val MAX_AVATAR_OWNER_ID_LEN = 40
        private const val TARGET_MAX_BYTES = 1_500_000
        private const val MAX_UPLOAD_BYTES = 5 * 1024 * 1024
        private const val MAX_AUDIO_UPLOAD_BYTES = 60 * 1024 * 1024
        private const val MAX_SHORT_VIDEO_BYTES = 25 * 1024 * 1024
        private const val MAX_SHORT_VIDEO_DURATION_MS = 30_999L
        private val SUPPORTED_VIDEO_MIME_TYPES = setOf("video/mp4", "video/quicktime", "video/webm", "video/x-m4v")
        private val SUPPORTED_VIDEO_EXTENSIONS = setOf("mp4", "mov", "webm", "m4v")

        internal fun audioMimeTypeForExtension(ext: String): String = when (ext.lowercase().trimStart('.')) {
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "m4a", "mp4", "alac" -> "audio/mp4"
            "aac" -> "audio/aac"
            "ogg", "opus" -> "audio/ogg"
            "aiff", "aif" -> "audio/aiff"
            "wma" -> "audio/x-ms-wma"
            else -> "audio/mpeg"
        }

        internal fun videoMimeTypeForExtension(ext: String): String = when (ext.lowercase().trimStart('.')) {
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "m4v" -> "video/x-m4v"
            else -> "video/mp4"
        }

        internal fun videoExtensionForMimeType(mime: String): String = when (mime.lowercase()) {
            "video/quicktime" -> "mov"
            "video/webm" -> "webm"
            "video/x-m4v" -> "m4v"
            else -> "mp4"
        }

        internal fun decodeLyricsBytes(bytes: ByteArray): String {
            if (bytes.isEmpty()) return ""
            return when {
                bytes.size >= 3 &&
                    bytes[0] == 0xEF.toByte() &&
                    bytes[1] == 0xBB.toByte() &&
                    bytes[2] == 0xBF.toByte() ->
                    bytes.copyOfRange(3, bytes.size).toString(Charsets.UTF_8)
                bytes.size >= 2 &&
                    bytes[0] == 0xFF.toByte() &&
                    bytes[1] == 0xFE.toByte() ->
                    bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16LE)
                bytes.size >= 2 &&
                    bytes[0] == 0xFE.toByte() &&
                    bytes[1] == 0xFF.toByte() ->
                    bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16BE)
                else -> {
                    val utf8 = bytes.toString(Charsets.UTF_8)
                    if (utf8.contains('\uFFFD')) {
                        bytes.toString(Charsets.ISO_8859_1)
                    } else {
                        utf8
                    }
                }
            }.removePrefix("\uFEFF")
        }
        private const val MAX_LYRICS_BYTES = 512 * 1024
        private const val DEFAULT_AUDIO_DURATION_MS = 210_000L
        private const val INITIAL_JPEG_QUALITY = 88
        private const val MIN_JPEG_QUALITY = 58

        internal fun calculateCenterSquareCrop(width: Int, height: Int): Rect {
            if (width <= 0 || height <= 0) return Rect()
            val side = minOf(width, height)
            val left = (width - side) / 2
            val top = (height - side) / 2
            return Rect(left, top, left + side, top + side)
        }

        internal fun buildAvatarFileName(
            scope: AvatarScope,
            ownerId: String = "",
            timestampMs: Long = System.currentTimeMillis()
        ): String {
            val sanitizedId = ownerId.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9_-]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(MAX_AVATAR_OWNER_ID_LEN)
            return if (sanitizedId.isNotEmpty()) {
                "${scope.filePrefix}_${sanitizedId}_$timestampMs.jpg"
            } else {
                "${scope.filePrefix}_$timestampMs.jpg"
            }
        }

        internal fun calculateTargetDimensions(
            width: Int,
            height: Int,
            maxDimensionPx: Int
        ): Pair<Int, Int> {
            if (width <= 0 || height <= 0) return 0 to 0
            val maxSide = max(width, height)
            if (maxSide <= maxDimensionPx) return width to height
            val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
            val targetWidth = (width * ratio).roundToInt().coerceAtLeast(1)
            val targetHeight = (height * ratio).roundToInt().coerceAtLeast(1)
            return targetWidth to targetHeight
        }

        internal fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
            var inSampleSize = 1
            if (width > maxDimensionPx || height > maxDimensionPx) {
                val halfWidth = width / 2
                val halfHeight = height / 2
                while ((halfWidth / inSampleSize) >= maxDimensionPx &&
                    (halfHeight / inSampleSize) >= maxDimensionPx
                ) {
                    inSampleSize *= 2
                }
            }
            return inSampleSize.coerceAtLeast(1)
        }

        internal fun parseCloudinaryUploadResponse(
            statusCode: Int,
            body: String,
            uploadPreset: String = "",
            invalidResponseMessage: String = "Phản hồi từ Cloudinary không chứa URL ảnh hợp lệ.",
            presetMissingMessage: String = "Upload preset \"$uploadPreset\" chưa tồn tại hoặc chưa bật chế độ unsigned trên Cloudinary.",
            failedReasonProvider: (String) -> String = { reason -> "Tải ảnh lên thất bại: $reason" },
            failedCodeMessage: String = "Tải ảnh lên thất bại (mã lỗi $statusCode)."
        ): Result<String> {
            val json = runCatching {
                JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject
            }.getOrNull()

            if (statusCode in 200..299) {
                val secureUrl = json?.get("secure_url")
                    ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                    ?.asString
                    ?.trim()
                    .orEmpty()
                val rawUrl = json?.get("url")
                    ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                    ?.asString
                    ?.trim()
                    ?.let { if (it.startsWith("http://")) "https://${it.removePrefix("http://")}" else it }
                    .orEmpty()
                val resolvedUrl = secureUrl.ifBlank { rawUrl }
                return if (resolvedUrl.startsWith("https://")) {
                    Result.success(resolvedUrl)
                } else {
                    Result.failure(IllegalStateException(invalidResponseMessage))
                }
            }

            val remoteMessage = json?.getAsJsonObject("error")
                ?.get("message")
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString
                ?.trim()
                .orEmpty()

            val friendlyMessage = when {
                remoteMessage.contains("upload preset", ignoreCase = true) -> presetMissingMessage
                remoteMessage.isNotBlank() -> failedReasonProvider(remoteMessage)
                else -> failedCodeMessage
            }
            return Result.failure(IllegalStateException(friendlyMessage))
        }
    }
}
