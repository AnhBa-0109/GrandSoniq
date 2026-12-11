package ntu.ntth.grandsoniq.core.model

/**
 * Chu kỳ thuê bao Premium liên kết với đơn VNPay qua orderId (Firestore collection: `subscriptions`).
 * Dùng `toSubscriptionSafe()` trong `core.network.FirestoreMappers` khi đọc từ Firestore để tránh lỗi `Timestamp -> Long`.
 */
data class Subscription(
    val id: String = "",
    val userId: String = "",
    val planType: String = "monthly",
    val amount: Long = 0L,
    val currency: String = "VND",
    val provider: String = "google_play",
    val status: String = "active",
    val startDate: Long = 0L,
    val endDate: Long = 0L,
    val orderId: String = "",
    val cancelledAt: Long? = null,
    val cancellationReason: String? = null
)
