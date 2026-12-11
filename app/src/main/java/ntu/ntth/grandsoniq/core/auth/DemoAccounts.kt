package ntu.ntth.grandsoniq.core.auth

/**
 * Danh sách tài khoản demo khớp với `users`, `user_roles` và `publishers` trên Firestore
 * để nhóm dễ dàng đăng nhập kiểm thử từng gói nghe, vai trò nghiệp vụ và trường hợp biên.
 */
data class DemoRoleAccount(
    val id: String,
    val label: String,
    val tierBadge: String,
    val roleBadge: String?,
    val statusBadge: String?,
    val email: String,
    val password: String,
    val description: String,
    val isGuestMode: Boolean = false,
    val isRestricted: Boolean = false
)

object DemoRoleAccounts {
    const val DEMO_PASSWORD = "GrandSoniq@123"

    val presets: List<DemoRoleAccount> = listOf(
        DemoRoleAccount(
            id = "guest",
            label = "Khách (Guest)",
            tierBadge = "Guest",
            roleBadge = null,
            statusBadge = null,
            email = "",
            password = "",
            description = "Chưa đăng nhập · Nghe thử theo chính sách tier_policies",
            isGuestMode = true
        ),
        DemoRoleAccount(
            id = "free",
            label = "Người nghe Free",
            tierBadge = "Free",
            roleBadge = null,
            statusBadge = null,
            email = "free@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "User mặc định (không có bản ghi user_roles) · Gói Free"
        ),
        DemoRoleAccount(
            id = "premium",
            label = "Người nghe Premium",
            tierBadge = "Premium",
            roleBadge = null,
            statusBadge = null,
            email = "premium@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "User mặc định · Gói Premium còn hạn, Lossless & Live Jam"
        ),
        DemoRoleAccount(
            id = "publisher_premium",
            label = "Đại diện Publisher (Premium)",
            tierBadge = "Premium",
            roleBadge = "Publisher",
            statusBadge = null,
            email = "artist.premium@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "User có role `publisher` + liên kết `publishers.representative_uid`"
        ),
        DemoRoleAccount(
            id = "editor_free",
            label = "Biên tập viên (Free)",
            tierBadge = "Free",
            roleBadge = "Editor",
            statusBadge = null,
            email = "editor@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Tách biệt Role & Tier: có role `editor` kiểm duyệt dù gói nghe là Free"
        ),
        DemoRoleAccount(
            id = "admin",
            label = "Quản trị viên (Admin)",
            tierBadge = "Premium",
            roleBadge = "Admin",
            statusBadge = null,
            email = "admin@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Role `admin`: quản lý User, cấp/thu hồi Role, Publisher & Tier Policies"
        ),
        DemoRoleAccount(
            id = "expired",
            label = "Premium hết hạn",
            tierBadge = "Hết hạn",
            roleBadge = null,
            statusBadge = "Hạ về Free",
            email = "expired@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Test hết hạn Premium · Bị hạ quyền xuống Free & nhắc gia hạn",
            isRestricted = true
        ),
        DemoRoleAccount(
            id = "locked",
            label = "Tài khoản bị khóa",
            tierBadge = "Free",
            roleBadge = null,
            statusBadge = "Bị khóa",
            email = "locked@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Test `account_status = locked` · Chặn mọi thao tác hoạt động",
            isRestricted = true
        )
    )
}
