package ntu.ntth.grandsoniq.feature.auth.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

internal class EmailVerificationApi @Inject constructor(private val auth: FirebaseAuth) {

    suspend fun sendCode(uid: String): JSONObject = post(uid, "send-code")

    suspend fun verifyCode(uid: String, code: String) {
        post(uid, "verify-code", JSONObject().put("code", code))
    }

    suspend fun sendChangeEmailCode(uid: String, newEmail: String): ChangeEmailChallenge {
        val response = post(
            uid,
            "send-change-email-code",
            JSONObject().put("newEmail", newEmail),
            passwordOnly = false
        )
        val challengeId = response.optString("challengeId")
        val resendAfterSeconds = response.optInt("resendAfterSeconds")
        if (challengeId.isBlank() || resendAfterSeconds <= 0) {
            throw EmailVerificationFailure("INTERNAL_ERROR")
        }
        return ChangeEmailChallenge(challengeId, resendAfterSeconds)
    }

    suspend fun confirmChangeEmail(uid: String, challengeId: String, newEmail: String, code: String) {
        val response = post(
            uid,
            "confirm-change-email",
            JSONObject().put("challengeId", challengeId).put("code", code),
            passwordOnly = false
        )
        if (!newEmail.equals(response.optString("email"), ignoreCase = true)) {
            throw EmailVerificationFailure("INTERNAL_ERROR")
        }
    }

    private suspend fun post(
        uid: String,
        path: String,
        body: JSONObject? = null,
        passwordOnly: Boolean = true
    ): JSONObject {
        Log.i(TAG, "step=$path phase=start")
        val user = auth.currentUser?.takeIf { it.uid == uid }
            ?: rejectLocally(path, "SESSION_UNAVAILABLE")
        if (user.email.isNullOrBlank()) rejectLocally(path, "EMAIL_UNAVAILABLE")

        val tokenResult = try {
            user.getIdToken(true).await()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "step=$path phase=token code=TOKEN_FAILED")
            throw error
        }
        if (passwordOnly && tokenResult.signInProvider != "password") {
            rejectLocally(path, "PROVIDER_NOT_ALLOWED")
        }
        val token = tokenResult.token?.takeIf { it.isNotBlank() }
            ?: rejectLocally(path, "TOKEN_UNAVAILABLE")
        if (auth.currentUser?.uid != uid) rejectLocally(path, "SESSION_CHANGED")

        return withContext(Dispatchers.IO) {
            val connection = URL("https://sendmail-khaki.vercel.app/api/$path")
                .openConnection() as HttpURLConnection
            var httpStatus: Int? = null
            try {
                connection.instanceFollowRedirects = false
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 45_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Accept", "application/json")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val status = connection.responseCode
                httpStatus = status
                val accepted = status in 200..299
                val stream = if (accepted) connection.inputStream else connection.errorStream
                val data = stream?.bufferedReader()?.use { reader ->
                    runCatching { JSONObject(reader.readText()) }.getOrNull()
                }
                if (accepted && data?.optBoolean("ok") == true) {
                    Log.i(TAG, "step=$path phase=response status=$status code=OK")
                    data
                } else {
                    val errorCode = data?.optString("error")?.takeIf { it in BackendErrorCodes }
                        ?: if (status == 401) "UNAUTHENTICATED" else "INTERNAL_ERROR"
                    Log.w(TAG, "step=$path phase=response status=$status code=$errorCode")
                    throw EmailVerificationFailure(
                        code = errorCode,
                        retryAfterSeconds = data?.optInt("retryAfterSeconds", -1)?.takeIf { it > 0 },
                        attemptsLeft = data?.optInt("attemptsLeft", -1)?.takeIf { it >= 0 }
                    )
                }
            } catch (error: IOException) {
                Log.w(TAG, "step=$path phase=http status=${httpStatus ?: "unavailable"} code=NETWORK_ERROR")
                throw error
            } finally {
                connection.disconnect()
            }
        }
    }
    private fun rejectLocally(path: String, reason: String): Nothing {
        Log.w(TAG, "step=$path phase=preflight code=$reason")
        throw EmailVerificationFailure("UNAUTHENTICATED")
    }

    private companion object {
        const val TAG = "EmailVerification"
        val BackendErrorCodes = setOf(
            "INVALID_FORMAT", "CODE_NOT_FOUND", "CODE_EXPIRED", "INVALID_CODE", "ALREADY_VERIFIED",
            "UNAUTHENTICATED", "METHOD_NOT_ALLOWED", "RATE_LIMITED", "TOO_MANY_ATTEMPTS",
            "INTERNAL_ERROR", "EMAIL_SEND_FAILED", "INVALID_EMAIL", "EMAIL_UNCHANGED",
            "EMAIL_IN_USE", "RECENT_LOGIN_REQUIRED"
        )
    }
}

internal data class ChangeEmailChallenge(val id: String, val resendAfterSeconds: Int)

internal class EmailVerificationFailure(
    val code: String,
    val retryAfterSeconds: Int? = null,
    val attemptsLeft: Int? = null
) : Exception()
