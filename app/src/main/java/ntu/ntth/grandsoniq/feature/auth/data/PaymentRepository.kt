package ntu.ntth.grandsoniq.feature.auth.data

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

internal enum class PaymentError { SESSION, NETWORK, NOT_FOUND, SYSTEM }

internal sealed interface PaymentResult<out T> {
    data class Success<T>(val value: T) : PaymentResult<T>
    data class Failure(val error: PaymentError) : PaymentResult<Nothing>
}

internal enum class PaymentOrderStatus { PENDING, PAID, FAILED, EXPIRED }

internal enum class PaymentOrigin {
    UPGRADE, MANAGEMENT;

    companion object {
        fun fromStored(value: String?): PaymentOrigin = entries.firstOrNull { it.name == value } ?: UPGRADE
    }
}

internal data class PendingPayment(
    val orderId: String,
    val amount: Long,
    val origin: PaymentOrigin = PaymentOrigin.UPGRADE
)

internal data class PaidPayment(val orderId: String, val amount: Long, val paidAt: Long?, val vnpTransactionNo: String?)

internal class PaymentCheckout(val order: PendingPayment, val paymentUrl: String)

private val OrderIdPattern = Regex("[A-Za-z0-9_-]{1,128}")

@Singleton
class PaymentRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val auth: FirebaseAuth
) {
    private val preferences = context.getSharedPreferences("pending_vnpay_orders", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    internal fun pendingOrder(uid: String): PendingPayment? {
        val orderId = preferences.getString("order:$uid", null) ?: return null
        val amount = preferences.getLong("amount:$uid", 0)
        return PendingPayment(orderId, amount, PaymentOrigin.fromStored(preferences.getString("origin:$uid", null)))
    }

    internal fun savePendingOrder(uid: String, order: PendingPayment): Boolean =
        preferences.edit()
            .putString("order:$uid", order.orderId)
            .putLong("amount:$uid", order.amount)
            .putString("origin:$uid", order.origin.name)
            .commit()

    internal fun clearPendingOrder(uid: String) {
        preferences.edit {
            remove("order:$uid")
            remove("amount:$uid")
            remove("origin:$uid")
        }
    }

    internal suspend fun createPayment(uid: String, origin: PaymentOrigin): PaymentResult<PaymentCheckout> {
        val url = PaymentBaseUrl.newBuilder().addPathSegments("api/create-payment").build()
        val result = authorizedRequest(uid, notFoundIsOrder = false, ::parsePaymentCheckout) { builder ->
            builder.url(url).post(ByteArray(0).toRequestBody())
        }
        val checkout = when (result) {
            is PaymentResult.Success -> result.value
            is PaymentResult.Failure -> return result
        }
        val order = checkout.order.copy(origin = origin)
        // Persist the destination with the order before showing checkout.
        if (!withContext(Dispatchers.IO) { savePendingOrder(uid, order) }) {
            return PaymentResult.Failure(PaymentError.SYSTEM)
        }
        return PaymentResult.Success(PaymentCheckout(order, checkout.paymentUrl))
    }

    internal suspend fun getOrderStatus(uid: String, orderId: String): PaymentResult<PaymentOrderStatus> {
        if (!OrderIdPattern.matches(orderId)) return PaymentResult.Failure(PaymentError.NOT_FOUND)
        val url = PaymentBaseUrl.newBuilder().addPathSegments("api/orders").addPathSegment(orderId).build()
        return authorizedRequest(uid, notFoundIsOrder = true, ::parsePaymentOrderStatus) { builder ->
            builder.url(url).get()
        }
    }

    internal suspend fun getPaymentHistory(uid: String): PaymentResult<List<PaidPayment>> {
        val url = PaymentBaseUrl.newBuilder().addPathSegments("api/orders").build()
        return authorizedRequest(uid, notFoundIsOrder = false, ::parsePaymentHistory) { builder ->
            builder.url(url).get()
        }
    }

    private suspend fun <T> authorizedRequest(
        uid: String,
        notFoundIsOrder: Boolean,
        parse: (String) -> T?,
        configure: (Request.Builder) -> Request.Builder
    ): PaymentResult<T> = withContext(Dispatchers.IO) {
        withTimeoutOrNull(15_000) {
            try {
                val user = auth.currentUser?.takeIf { it.uid == uid }
                    ?: return@withTimeoutOrNull PaymentResult.Failure(PaymentError.SESSION)
                repeat(2) { attempt ->
                    val token = user.getIdToken(true).await().token?.takeIf { it.isNotBlank() }
                    if (token == null || auth.currentUser?.uid != uid) {
                        return@withTimeoutOrNull PaymentResult.Failure(PaymentError.SESSION)
                    }
                    val request = configure(Request.Builder())
                        .header("Authorization", "Bearer $token")
                        .header("Accept", "application/json")
                        .build()
                    val response = execute(request)
                    if (auth.currentUser?.uid != uid) {
                        return@withTimeoutOrNull PaymentResult.Failure(PaymentError.SESSION)
                    }
                    if (response.status == 401 && attempt == 0) return@repeat
                    return@withTimeoutOrNull when (response.status) {
                        200 -> parse(response.body)?.let { PaymentResult.Success(it) }
                            ?: PaymentResult.Failure(PaymentError.SYSTEM)
                        401 -> PaymentResult.Failure(PaymentError.SESSION)
                        404 -> PaymentResult.Failure(
                            if (notFoundIsOrder) PaymentError.NOT_FOUND else PaymentError.SYSTEM
                        )
                        else -> PaymentResult.Failure(PaymentError.SYSTEM)
                    }
                }
                PaymentResult.Failure(PaymentError.SESSION)
            } catch (_: FirebaseAuthException) {
                PaymentResult.Failure(PaymentError.SESSION)
            } catch (_: FirebaseNetworkException) {
                PaymentResult.Failure(PaymentError.NETWORK)
            } catch (_: IOException) {
                PaymentResult.Failure(PaymentError.NETWORK)
            } catch (_: JsonParseException) {
                PaymentResult.Failure(PaymentError.SYSTEM)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                PaymentResult.Failure(PaymentError.SYSTEM)
            }
        } ?: PaymentResult.Failure(PaymentError.NETWORK)
    }

    private suspend fun execute(request: Request): PaymentHttpResponse =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use {
                            PaymentHttpResponse(it.code, if (it.code == 200) it.body?.string().orEmpty() else "")
                        }
                        continuation.resume(result)
                    } catch (error: IOException) {
                        continuation.resumeWithException(error)
                    }
                }
            })
        }

    private data class PaymentHttpResponse(val status: Int, val body: String)

    private companion object {
        val PaymentBaseUrl = "https://$PAYMENT_BACKEND_HOST/".toHttpUrl()
    }
}

internal fun parsePaymentCheckout(body: String): PaymentCheckout? {
    val json = parsePaymentJson(body) ?: return null
    val orderId = json.string("orderId")?.takeIf(OrderIdPattern::matches) ?: return null
    val amount = json.get("amount")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
        ?.asString?.toLongOrNull()?.takeIf { it > 0 } ?: return null
    val paymentUrl = json.string("paymentUrl") ?: return null
    if (strictHttpsUri(paymentUrl)?.host?.equals("sandbox.vnpayment.vn", ignoreCase = true) != true) return null
    return PaymentCheckout(PendingPayment(orderId, amount), paymentUrl)
}

internal fun parsePaymentOrderStatus(body: String): PaymentOrderStatus? =
    when (parsePaymentJson(body)?.string("status")) {
        "PENDING" -> PaymentOrderStatus.PENDING
        "PAID" -> PaymentOrderStatus.PAID
        "FAILED" -> PaymentOrderStatus.FAILED
        "EXPIRED", "CANCELLED" -> PaymentOrderStatus.EXPIRED
        else -> null
    }

internal fun parsePaymentHistory(body: String): List<PaidPayment>? {
    val orders = parsePaymentJson(body)?.get("orders")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
    return orders.map { element ->
        val order = element.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val orderId = order.string("orderId")?.takeIf(OrderIdPattern::matches) ?: return null
        val amount = order.get("amount")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?.asString?.toLongOrNull()?.takeIf { it > 0 } ?: return null
        val paidAt = order.get("paidAt")?.takeUnless { it.isJsonNull }?.let {
            it.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
                ?.asString?.toLongOrNull()?.takeIf { time -> time >= 0 } ?: return null
        }
        val transaction = order.get("vnpTransactionNo")?.takeUnless { it.isJsonNull }?.let {
            it.takeIf { it.isJsonPrimitive && (it.asJsonPrimitive.isString || it.asJsonPrimitive.isNumber) }
                ?.asString?.takeIf { value -> value.isNotBlank() } ?: return null
        }
        PaidPayment(orderId, amount, paidAt, transaction)
    }
}

private fun parsePaymentJson(body: String): JsonObject? = try {
    JsonParser.parseString(body).takeIf { it.isJsonObject }?.asJsonObject
} catch (_: JsonParseException) {
    null
}

private fun JsonObject.string(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
