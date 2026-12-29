package ntu.ntth.grandsoniq.core.model

/**
 * Thông tin một thiết bị / phiên đăng nhập đang hoạt động của người dùng (`user_devices/{device_id}`).
 */
data class DeviceSession(
    val deviceId: String = "",
    val userId: String = "",
    val sessionToken: String = "",
    val deviceName: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val osVersion: String = "",
    val appVersion: String = "",
    val platform: String = "android",
    val sessionStatus: String = STATUS_ACTIVE,
    val signedInAt: Long = 0L,
    val lastActiveAt: Long = 0L,
    val revokedAt: Long = 0L,
    val revokedByDeviceId: String = "",
    val revokedByDeviceName: String = "",
    val isCurrentDevice: Boolean = false
) {
    val isRevoked: Boolean
        get() = sessionStatus.equals(STATUS_REVOKED, ignoreCase = true)

    val isActive: Boolean
        get() = !isRevoked

    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_REVOKED = "revoked"
        const val PLATFORM_ANDROID = "android"
        const val PLATFORM_IOS = "ios"
        const val PLATFORM_WEB = "web"
    }
}

/**
 * Sự kiện báo thiết bị hiện tại đã bị đăng xuất từ xa từ một thiết bị khác.
 */
data class RemoteSignOutEvent(
    val revokedByDeviceName: String = "",
    val revokedAt: Long = 0L
)
