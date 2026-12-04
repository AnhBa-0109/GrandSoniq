package ntu.ntth.grandsoniq.feature.auth.data

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.core.net.toUri
import com.facebook.AccessToken
import com.facebook.FacebookSdk
import com.facebook.GraphRequest
import com.facebook.Profile
import com.facebook.login.LoginManager
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.toUserSafe
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

interface AuthRepository {
    val currentUserUid: String?
    fun observeCurrentUser(): Flow<User?>
    suspend fun signInWithEmail(email: String, password: String): Result<User>
    suspend fun registerWithEmail(displayName: String, email: String, password: String): Result<User>
    suspend fun signInWithFacebookToken(accessToken: String): Result<User>
    suspend fun signInWithGoogle(idToken: String): Result<User>
    suspend fun sendPasswordResetEmail(email: String): Result<Unit>
    suspend fun updateDisplayName(displayName: String): Result<User>
    suspend fun resendVerificationEmail(): Result<Unit>
    suspend fun checkEmailVerifiedSilently(): User?
    suspend fun deleteUnverifiedCurrentUser()
    fun signOut()
}

class EmailNotVerifiedException : IllegalStateException("Email chưa được xác thực.")

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    @ApplicationContext private val appContext: Context
) : AuthRepository {

    private val repairingUids = ConcurrentHashMap.newKeySet<String>()
    private val userRefreshTrigger = kotlinx.coroutines.flow.MutableStateFlow(0)

    private data class FacebookProfileInfo(
        val fbUserId: String = "",
        val name: String = "",
        val email: String = "",
        val avatarUrl: String = ""
    )

    override val currentUserUid: String?
        get() = auth.currentUser?.uid

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeCurrentUser(): Flow<User?> =
        userRefreshTrigger.flatMapLatest {
            callbackFlow {
                ensureFacebookSdkInitialized()
                var userDocListener: ListenerRegistration? = null

                val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    userDocListener?.remove()
                    userDocListener = null

                    val firebaseUser = firebaseAuth.currentUser
                    val isUnverifiedEmailUser = firebaseUser != null &&
                        firebaseUser.providerData.any { it.providerId == "password" } &&
                        !firebaseUser.isEmailVerified
                    if (firebaseUser == null || isUnverifiedEmailUser) {
                        trySend(null)
                    } else {
                        val initialUser = firebaseUser.toFallbackUser()
                        trySend(initialUser)

                        userDocListener = firestore.collection(COLLECTION_USERS)
                            .document(firebaseUser.uid)
                            .addSnapshotListener { snapshot, _ ->
                                val synced = snapshot?.toUserSafe()
                                if (synced != null) {
                                    val mergedAvatar = choosePreferredAvatar(
                                        primary = synced.avatarUrl,
                                        fallback = initialUser.avatarUrl
                                    )
                                    val mergedUser = synced.copy(avatarUrl = mergedAvatar)
                                    trySend(mergedUser)
                                    if (needsFacebookAvatarRepair(firebaseUser, mergedAvatar) &&
                                        repairingUids.add(firebaseUser.uid)
                                    ) {
                                        launch {
                                            try {
                                                val repaired = repairFacebookAvatarIfPossible(firebaseUser)
                                                if (!repaired.isNullOrBlank()) {
                                                    trySend(mergedUser.copy(avatarUrl = repaired))
                                                }
                                            } finally {
                                                repairingUids.remove(firebaseUser.uid)
                                            }
                                        }
                                    }
                                } else if (needsFacebookAvatarRepair(firebaseUser, initialUser.avatarUrl) &&
                                    repairingUids.add(firebaseUser.uid)
                                ) {
                                    launch {
                                        try {
                                            val repaired = repairFacebookAvatarIfPossible(firebaseUser)
                                            if (!repaired.isNullOrBlank()) {
                                                trySend(initialUser.copy(avatarUrl = repaired))
                                            }
                                        } finally {
                                            repairingUids.remove(firebaseUser.uid)
                                        }
                                    }
                                }
                            }
                    }
                }
                auth.addAuthStateListener(authListener)
                awaitClose {
                    userDocListener?.remove()
                    auth.removeAuthStateListener(authListener)
                }
            }
        }.flowOn(Dispatchers.IO)

    override suspend fun signInWithEmail(email: String, password: String): Result<User> =
        withContext(Dispatchers.IO) {
            runCatching {
                val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
                val firebaseUser = result.user ?: error("Không lấy được thông tin tài khoản Firebase")
                if (!firebaseUser.isEmailVerified) {
                    throw EmailNotVerifiedException()
                }
                syncUserDocument(firebaseUser)
            }.recoverCatching { throw mapAuthException(it) }
        }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String
    ): Result<User> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = displayName.trim()
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val firebaseUser = result.user ?: error("Không tạo được tài khoản Firebase")
            firebaseUser.sendEmailVerification().await()
            if (cleanName.isNotBlank()) {
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                runCatching { firebaseUser.updateProfile(profileUpdates).await() }
            }
            syncUserDocument(firebaseUser, explicitDisplayName = cleanName)
        }.recoverCatching { throw mapAuthException(it) }
    }

    override suspend fun resendVerificationEmail(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val user = auth.currentUser
                ?: throw IllegalStateException("Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại.")
            user.sendEmailVerification().await()
            Unit
        }.recoverCatching { throw mapAuthException(it) }
    }

    override suspend fun checkEmailVerifiedSilently(): User? = withContext(Dispatchers.IO) {
        runCatching {
            val user = auth.currentUser ?: return@runCatching null
            user.reload().await()
            if (user.isEmailVerified) {
                runCatching { user.getIdToken(true).await() }
                val synced = syncUserDocument(user)
                userRefreshTrigger.value += 1
                synced
            } else null
        }.getOrNull()
    }

    override suspend fun signInWithFacebookToken(accessToken: String): Result<User> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureFacebookSdkInitialized()
                coroutineScope {
                    val fbProfileDeferred = async {
                        withTimeoutOrNull(8_000L) {
                            fetchFacebookProfile(accessToken)
                        } ?: FacebookProfileInfo()
                    }
                    val authDeferred = async {
                        val credential = FacebookAuthProvider.getCredential(accessToken)
                        auth.signInWithCredential(credential).await()
                    }

                    val result = authDeferred.await()
                    val firebaseUser = result.user
                        ?: error("Không lấy được thông tin người dùng Facebook từ Firebase")
                    val fbProfile = fbProfileDeferred.await()
                    val additionalProfile = extractAdditionalFacebookProfile(result.additionalUserInfo?.profile)

                    val resolvedName = fbProfile.name.ifBlank { additionalProfile.name }
                    val resolvedEmail = fbProfile.email.ifBlank { additionalProfile.email }
                    val fallbackFbId = fbProfile.fbUserId
                        .ifBlank { additionalProfile.fbUserId }
                        .ifBlank {
                            firebaseUser.providerData
                                .firstOrNull { it.providerId == FacebookAuthProvider.PROVIDER_ID }
                                ?.uid
                                .orEmpty()
                        }
                    val encodedToken = URLEncoder.encode(accessToken, "UTF-8")
                    val tokenPictureUrl = if (fallbackFbId.isNotBlank()) {
                        "https://graph.facebook.com/$fallbackFbId/picture?width=400&height=400&access_token=$encodedToken"
                    } else {
                        "https://graph.facebook.com/me/picture?width=400&height=400&access_token=$encodedToken"
                    }
                    val sdkCachedAvatar = runCatching {
                        Profile.getCurrentProfile()?.getProfilePictureUri(400, 400)?.toString()
                    }.getOrNull().orEmpty()

                    val resolvedAvatar = choosePreferredAvatar(
                        primary = choosePreferredAvatar(fbProfile.avatarUrl, additionalProfile.avatarUrl),
                        fallback = tokenPictureUrl.ifBlank { sdkCachedAvatar }
                    )

                    if (resolvedAvatar.isNotBlank() || resolvedName.isNotBlank()) {
                        val updates = UserProfileChangeRequest.Builder().apply {
                            if (firebaseUser.displayName.isNullOrBlank() && resolvedName.isNotBlank()) {
                                setDisplayName(resolvedName)
                            }
                            if (resolvedAvatar.isNotBlank()) {
                                setPhotoUri(resolvedAvatar.toUri())
                            }
                        }.build()
                        runCatching { firebaseUser.updateProfile(updates).await() }
                    }

                    syncUserDocument(
                        firebaseUser = firebaseUser,
                        explicitDisplayName = resolvedName,
                        explicitEmail = resolvedEmail,
                        explicitAvatarUrl = resolvedAvatar,
                        fallbackName = "Người dùng Facebook"
                    )
                }
            }.recoverCatching { throw mapAuthException(it) }
        }

    override suspend fun signInWithGoogle(idToken: String): Result<User> =
        withContext(Dispatchers.IO) {
            runCatching {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val result = auth.signInWithCredential(credential).await()
                val user = result.user ?: error("Không tìm thấy tài khoản Firebase")
                syncUserDocument(user)
            }
        }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                auth.sendPasswordResetEmail(email.trim()).await()
                Unit
            }.recoverCatching { throw mapAuthException(it) }
        }

    override suspend fun updateDisplayName(displayName: String): Result<User> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanName = displayName.trim()
                require(cleanName.isNotBlank()) { "Vui lòng nhập tên hiển thị" }
                val firebaseUser = auth.currentUser ?: error("Bạn chưa đăng nhập")
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                runCatching { firebaseUser.updateProfile(profileUpdates).await() }
                syncUserDocument(
                    firebaseUser = firebaseUser,
                    explicitDisplayName = cleanName
                )
            }.recoverCatching { throw mapAuthException(it) }
        }

    override fun signOut() {
        auth.signOut()
        runCatching {
            if (ensureFacebookSdkInitialized() || FacebookSdk.isInitialized()) {
                LoginManager.getInstance().logOut()
            }
        }
    }

    override suspend fun deleteUnverifiedCurrentUser(): Unit = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user != null && !user.isEmailVerified) {
            val uid = user.uid
            // 1. Xóa document user rác trên Firestore
            runCatching {
                firestore.collection(COLLECTION_USERS).document(uid).delete().await()
            }
            // 2. Xóa hẳn tài khoản trên Firebase Authentication
            runCatching {
                user.delete().await()
            }.onFailure {
                // Nếu xóa thất bại do mạng yếu thì vẫn đăng xuất phiên cục bộ
                auth.signOut()
            }
        } else {
            auth.signOut()
        }
    }

    @Suppress("DEPRECATION")
    private fun ensureFacebookSdkInitialized(): Boolean {
        if (FacebookSdk.isInitialized()) return true
        val appId = runCatching { appContext.getString(R.string.facebook_app_id).trim() }.getOrDefault("")
        val clientToken = runCatching { appContext.getString(R.string.facebook_client_token).trim() }.getOrDefault("")
        if (
            appId.isBlank() ||
            appId == PLACEHOLDER_APP_ID ||
            clientToken.isBlank() ||
            clientToken == PLACEHOLDER_CLIENT_TOKEN
        ) {
            return false
        }
        return runCatching {
            FacebookSdk.setApplicationId(appId)
            FacebookSdk.setClientToken(clientToken)
            FacebookSdk.sdkInitialize(appContext)
            true
        }.getOrDefault(false)
    }

    private fun isBrokenOrExpiredFacebookAvatarUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isBlank()) return true
        if (clean.contains("graph.facebook.com", ignoreCase = true) &&
            !clean.contains("access_token=", ignoreCase = true)
        ) {
            return true
        }
        if (clean.contains("fbsbx.com", ignoreCase = true) ||
            clean.contains("fbcdn.net", ignoreCase = true)
        ) {
            val extEpoch = Regex("[?&]ext=(\\d+)").find(clean)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (extEpoch != null && extEpoch <= System.currentTimeMillis() / 1000L + 60L) {
                return true
            }
        }
        return false
    }

    private fun choosePreferredAvatar(primary: String, fallback: String): String {
        val cleanPrimary = primary.trim()
        val cleanFallback = fallback.trim()
        return when {
            cleanPrimary.isNotBlank() && !isBrokenOrExpiredFacebookAvatarUrl(cleanPrimary) -> cleanPrimary
            cleanFallback.isNotBlank() && !isBrokenOrExpiredFacebookAvatarUrl(cleanFallback) -> cleanFallback
            cleanPrimary.isNotBlank() -> cleanPrimary
            else -> cleanFallback
        }
    }

    private fun needsFacebookAvatarRepair(firebaseUser: FirebaseUser, avatarUrl: String): Boolean {
        val isFacebookUser = firebaseUser.providerData.any {
            it.providerId == FacebookAuthProvider.PROVIDER_ID
        }
        if (!isFacebookUser) return false
        return isBrokenOrExpiredFacebookAvatarUrl(avatarUrl) ||
            avatarUrl.contains("graph.facebook.com", ignoreCase = true)
    }

    private suspend fun repairFacebookAvatarIfPossible(firebaseUser: FirebaseUser): String? {
        ensureFacebookSdkInitialized()
        val token = runCatching { AccessToken.getCurrentAccessToken() }.getOrNull()
            ?.takeIf { !it.isExpired }
            ?.token
            ?: return null
        val profile = fetchFacebookProfile(token)
        val avatar = profile.avatarUrl.ifBlank {
            val fbId = profile.fbUserId.ifBlank {
                firebaseUser.providerData
                    .firstOrNull { it.providerId == FacebookAuthProvider.PROVIDER_ID }
                    ?.uid
                    .orEmpty()
            }
            val encodedToken = URLEncoder.encode(token, "UTF-8")
            if (fbId.isNotBlank()) {
                "https://graph.facebook.com/$fbId/picture?width=400&height=400&access_token=$encodedToken"
            } else {
                "https://graph.facebook.com/me/picture?width=400&height=400&access_token=$encodedToken"
            }
        }
        if (avatar.isBlank()) return null

        runCatching {
            val updates = UserProfileChangeRequest.Builder()
                .setPhotoUri(avatar.toUri())
                .build()
            firebaseUser.updateProfile(updates).await()
        }
        runCatching {
            firestore.collection(COLLECTION_USERS)
                .document(firebaseUser.uid)
                .set(mapOf("avatarUrl" to avatar), SetOptions.merge())
                .await()
        }
        return avatar
    }

    private fun fetchFacebookProfile(accessTokenString: String): FacebookProfileInfo {
        ensureFacebookSdkInitialized()
        val sdkToken = runCatching { AccessToken.getCurrentAccessToken() }.getOrNull()
            ?.takeIf { it.token == accessTokenString }

        var sdkInfo: FacebookProfileInfo? = null
        if (sdkToken != null) {
            sdkInfo = runCatching {
                val request = GraphRequest.newMeRequest(sdkToken) { _, _ -> }.apply {
                    parameters = Bundle().apply {
                        putString("fields", "id,name,email,picture.width(400).height(400)")
                    }
                }
                val response = request.executeAndWait()
                if (response.error != null) {
                    Log.w(TAG, "Facebook GraphRequest error: ${response.error?.errorMessage}")
                }
                parseGraphProfileJson(response.jsonObject, accessTokenString)
            }.getOrNull()
            if (sdkInfo != null &&
                sdkInfo.avatarUrl.isNotBlank() &&
                !sdkInfo.avatarUrl.contains("graph.facebook.com", ignoreCase = true)
            ) {
                return sdkInfo
            }
        }

        val httpsInfo = fetchFacebookProfileOverHttps(accessTokenString)
        return FacebookProfileInfo(
            fbUserId = httpsInfo.fbUserId.ifBlank { sdkInfo?.fbUserId.orEmpty() },
            name = httpsInfo.name.ifBlank { sdkInfo?.name.orEmpty() },
            email = httpsInfo.email.ifBlank { sdkInfo?.email.orEmpty() },
            avatarUrl = choosePreferredAvatar(httpsInfo.avatarUrl, sdkInfo?.avatarUrl.orEmpty())
        )
    }

    private fun fetchFacebookProfileOverHttps(accessTokenString: String): FacebookProfileInfo {
        val encodedToken = URLEncoder.encode(accessTokenString, "UTF-8")
        val meInfo = runCatching {
            val endpoint =
                "https://graph.facebook.com/me?fields=id,name,email,picture.width(400).height(400)&access_token=$encodedToken"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseGraphProfileJson(JSONObject(body), accessTokenString)
                } else {
                    Log.w(TAG, "Graph HTTPS status=${conn.responseCode}")
                    FacebookProfileInfo()
                }
            } finally {
                conn.disconnect()
            }
        }.onFailure { err ->
            Log.w(TAG, "Graph HTTPS failed: ${err.localizedMessage}")
        }.getOrDefault(FacebookProfileInfo())

        if (meInfo.avatarUrl.isNotBlank() &&
            !meInfo.avatarUrl.contains("graph.facebook.com", ignoreCase = true)
        ) {
            return meInfo
        }

        val directPictureCdn = fetchFacebookPictureCdnOverHttps(encodedToken)
        return if (directPictureCdn.isNotBlank()) {
            meInfo.copy(avatarUrl = directPictureCdn)
        } else {
            meInfo
        }
    }

    private fun fetchFacebookPictureCdnOverHttps(encodedToken: String): String {
        return runCatching {
            val endpoint =
                "https://graph.facebook.com/me/picture?width=400&height=400&redirect=false&access_token=$encodedToken"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    JSONObject(body).optJSONObject("data")
                        ?.optString("url")
                        ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                        .orEmpty()
                } else {
                    Log.w(TAG, "Graph me/picture HTTPS status=${conn.responseCode}")
                    ""
                }
            } finally {
                conn.disconnect()
            }
        }.onFailure { err ->
            Log.w(TAG, "Graph me/picture HTTPS failed: ${err.localizedMessage}")
        }.getOrDefault("")
    }

    private fun parseGraphProfileJson(
        json: JSONObject?,
        accessTokenString: String
    ): FacebookProfileInfo {
        json ?: return FacebookProfileInfo()
        val fbId = json.optString("id").takeIf { !it.equals("null", ignoreCase = true) }.orEmpty()
        val name = json.optString("name").takeIf { !it.equals("null", ignoreCase = true) }.orEmpty()
        val email = json.optString("email").takeIf { !it.equals("null", ignoreCase = true) }.orEmpty()
        val cdnAvatar = json.optJSONObject("picture")
            ?.optJSONObject("data")
            ?.optString("url")
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            .orEmpty()
        val resolvedAvatar = cdnAvatar.ifBlank {
            if (fbId.isNotBlank()) {
                val encodedToken = URLEncoder.encode(accessTokenString, "UTF-8")
                "https://graph.facebook.com/$fbId/picture?width=400&height=400&access_token=$encodedToken"
            } else {
                ""
            }
        }
        return FacebookProfileInfo(
            fbUserId = fbId,
            name = name,
            email = email,
            avatarUrl = resolvedAvatar
        )
    }

    private fun extractAdditionalFacebookProfile(profile: Map<String, Any>?): FacebookProfileInfo {
        profile ?: return FacebookProfileInfo()
        val fbId = (profile["id"] as? String).orEmpty()
        val name = (profile["name"] as? String).orEmpty()
        val email = (profile["email"] as? String).orEmpty()
        val avatarUrl = when (val pic = profile["picture"]) {
            is String -> pic
            is Map<*, *> -> {
                val data = pic["data"] as? Map<*, *>
                (data?.get("url") as? String) ?: (pic["url"] as? String).orEmpty()
            }

            else -> ""
        }.trim()
        return FacebookProfileInfo(
            fbUserId = fbId,
            name = name,
            email = email,
            avatarUrl = avatarUrl
        )
    }

    private suspend fun syncUserDocument(
        firebaseUser: FirebaseUser,
        explicitDisplayName: String = "",
        explicitEmail: String = "",
        explicitAvatarUrl: String = "",
        fallbackName: String = "Người dùng"
    ): User {
        val userRef = firestore.collection(COLLECTION_USERS).document(firebaseUser.uid)
        val existingSnap = withTimeoutOrNull(6_000L) {
            runCatching { userRef.get().await() }.getOrNull()
        }
        val existingUser = existingSnap?.toUserSafe()

        val resolvedName = explicitDisplayName.ifBlank {
            existingUser?.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.displayName.orEmpty().ifBlank {
                    firebaseUser.email.orEmpty().substringBefore("@").ifBlank { fallbackName }
                }
        }
        val resolvedEmail = explicitEmail.ifBlank {
            firebaseUser.email.orEmpty().ifBlank { existingUser?.email.orEmpty() }
        }
        val resolvedAvatar = choosePreferredAvatar(
            primary = explicitAvatarUrl,
            fallback = choosePreferredAvatar(
                primary = firebaseUser.photoUrl?.toString().orEmpty(),
                fallback = existingUser?.avatarUrl.orEmpty()
            )
        )

        val isNewDoc = existingSnap == null || !existingSnap.exists()
        val isLockedAccount = existingUser?.accountStatus?.equals("locked", ignoreCase = true) == true ||
            existingUser?.accountStatus?.equals("suspended", ignoreCase = true) == true

        if (isLockedAccount) {
            return existingUser!!.copy(
                uid = firebaseUser.uid,
                displayName = resolvedName,
                email = resolvedEmail,
                avatarUrl = resolvedAvatar
            )
        }

        val payload = hashMapOf<String, Any>(
            "uid" to firebaseUser.uid,
            "displayName" to resolvedName,
            "email" to resolvedEmail,
            "avatarUrl" to resolvedAvatar
        )

        if (isNewDoc) {
            payload["favoriteSongIds"] = emptyList<String>()
            payload["recentSongIds"] = emptyList<String>()
            payload["followingArtistIds"] = emptyList<String>()
            payload["followingUserIds"] = emptyList<String>()
            payload["savedAlbumIds"] = emptyList<String>()
            payload["savedPlaylistIds"] = emptyList<String>()
            payload["listeningTier"] = "free"
            payload["isPremium"] = false
            payload["adminRoles"] = emptyList<String>()
            payload["managedArtistIds"] = emptyList<String>()
            payload["accountStatus"] = "active"
            payload["settings"] = mapOf(
                "audioQuality" to "high",
                "wifiOnlyDownload" to true,
                "dataSaver" to false
            )
            payload["createdAt"] = Timestamp.now()
        }

        withTimeoutOrNull(6_000L) {
            runCatching {
                userRef.set(payload, SetOptions.merge()).await()
            }
        }

        return existingUser?.copy(
            uid = firebaseUser.uid,
            displayName = resolvedName,
            email = resolvedEmail,
            avatarUrl = resolvedAvatar
        ) ?: User(
            uid = firebaseUser.uid,
            displayName = resolvedName,
            email = resolvedEmail,
            avatarUrl = resolvedAvatar
        )
    }

    private fun FirebaseUser.toFallbackUser(): User {
        ensureFacebookSdkInitialized()
        val firebasePhoto = photoUrl?.toString().orEmpty()
        val currentToken = runCatching { AccessToken.getCurrentAccessToken() }.getOrNull()
            ?.takeIf { !it.isExpired }
        val fbId = providerData
            .firstOrNull { it.providerId == FacebookAuthProvider.PROVIDER_ID }
            ?.uid
            .orEmpty()
        val tokenUrl = if (currentToken != null && fbId.isNotBlank()) {
            val encoded = URLEncoder.encode(currentToken.token, "UTF-8")
            "https://graph.facebook.com/$fbId/picture?width=400&height=400&access_token=$encoded"
        } else {
            ""
        }
        val sdkPic = runCatching {
            Profile.getCurrentProfile()?.getProfilePictureUri(400, 400)?.toString()
        }.getOrNull().orEmpty()
        return User(
            uid = uid,
            displayName = displayName.orEmpty().ifBlank {
                email.orEmpty().substringBefore("@").ifBlank { "Người dùng" }
            },
            email = email.orEmpty(),
            avatarUrl = choosePreferredAvatar(
                primary = firebasePhoto,
                fallback = tokenUrl.ifBlank { sdkPic }
            )
        )
    }

    private fun mapAuthException(error: Throwable): IllegalStateException {
        if (error is EmailNotVerifiedException) return error
        val message = when (error) {
            is FirebaseAuthUserCollisionException ->
                "Email tài khoản Facebook này đã được đăng ký bằng phương thức khác. Hãy đăng nhập bằng email hoặc phương thức trước đó."

            is FirebaseAuthWeakPasswordException ->
                "Mật khẩu quá yếu. Vui lòng chọn mật khẩu tối thiểu 6 ký tự."

            is FirebaseAuthInvalidCredentialsException ->
                "Thông tin đăng nhập không hợp lệ hoặc phiên Facebook đã hết hạn."

            is FirebaseAuthInvalidUserException ->
                "Tài khoản không tồn tại hoặc đã bị vô hiệu hóa."

            is FirebaseNetworkException ->
                "Không có kết nối mạng. Vui lòng kiểm tra Internet và thử lại."

            is FirebaseAuthException -> when (error.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Phương thức đăng nhập này chưa được kích hoạt trên hệ thống."

                else -> error.localizedMessage ?: "Lỗi xác thực (${error.errorCode})."
            }

            else -> error.localizedMessage ?: "Xác thực thất bại. Vui lòng thử lại."
        }
        return IllegalStateException(message, error)
    }

    companion object {
        private const val TAG = "AuthRepository"
        private const val COLLECTION_USERS = "users"
        private const val PLACEHOLDER_APP_ID = "YOUR_FACEBOOK_APP_ID"
        private const val PLACEHOLDER_CLIENT_TOKEN = "YOUR_FACEBOOK_CLIENT_TOKEN"
    }
}
