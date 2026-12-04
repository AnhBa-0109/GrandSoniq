package ntu.ntth.grandsoniq.feature.auth.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

internal class EmailVerificationApi @Inject constructor(private val auth: FirebaseAuth) {

    suspend fun sendCode(uid: String): JSONObject = post(uid, "send-code")

    suspend fun verifyCode(uid: String, code: String) {
        post(uid, "verify-code", JSONObject().put("code", code))
    }

    private suspend fun post(uid: String, path: String, body: JSONObject? = null): JSONObject {
        val user = auth.currentUser?.takeIf { it.uid == uid } ?: throw EmailVerificationFailure("UNAUTHENTICATED")
        val token = user.getIdToken(true).await().token?.takeIf { it.isNotBlank() }
            ?: throw EmailVerificationFailure("UNAUTHENTICATED")
        if (auth.currentUser?.uid != uid) throw EmailVerificationFailure("UNAUTHENTICATED")

        return withContext(Dispatchers.IO) {
            val connection = URL("https://sendmail-khaki.vercel.app/api/$path")
                .openConnection() as HttpURLConnection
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
                val accepted = status in 200..299
                val stream = if (accepted) connection.inputStream else connection.errorStream
                val data = stream?.bufferedReader()?.use { reader ->
                    runCatching { JSONObject(reader.readText()) }.getOrNull()
                }
                if (accepted && data?.optBoolean("ok") == true) {
                    data
                } else {
                    throw EmailVerificationFailure(
                        code = data?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: if (status == 401) "UNAUTHENTICATED" else "INTERNAL_ERROR",
                        retryAfterSeconds = data?.optInt("retryAfterSeconds", -1)?.takeIf { it > 0 },
                        attemptsLeft = data?.optInt("attemptsLeft", -1)?.takeIf { it >= 0 }
                    )
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}

internal class EmailVerificationFailure(
    val code: String,
    val retryAfterSeconds: Int? = null,
    val attemptsLeft: Int? = null
) : Exception()
