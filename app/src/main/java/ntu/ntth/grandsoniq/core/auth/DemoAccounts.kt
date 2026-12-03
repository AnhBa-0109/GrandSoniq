package ntu.ntth.grandsoniq.core.auth

/**
 * Danh sách tài khoản demo khớp với script `scripts/firebase/seed_roles_demo.js`
 * để nhóm dễ dàng đăng nhập kiểm thử từng gói nghe, vai trò quản trị và trường hợp biên.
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
            description = "Chưa đăng nhập · Chỉ nghe nhạc Free tiêu chuẩn",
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
            description = "Gói Free · Tạo playlist cá nhân, không tải offline/Lossless"
        ),
        DemoRoleAccount(
            id = "premium",
            label = "Người nghe Premium",
            tierBadge = "Premium",
            roleBadge = null,
            statusBadge = null,
            email = "premium@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Gói Premium còn hạn · Phát nhạc Premium, Lossless, tải Offline"
        ),
        DemoRoleAccount(
            id = "artist_premium",
            label = "Nghệ sĩ + Premium",
            tierBadge = "Premium",
            roleBadge = "Artist",
            statusBadge = null,
            email = "artist.premium@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Vừa có gói Premium vừa có vai trò Artist quản lý nhạc riêng"
        ),
        DemoRoleAccount(
            id = "editor_free",
            label = "Biên tập viên (Free)",
            tierBadge = "Free",
            roleBadge = "Editor",
            statusBadge = null,
            email = "editor@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Tách biệt quyền: có quyền Editor catalog dù gói nghe là Free"
        ),
        DemoRoleAccount(
            id = "admin",
            label = "Quản trị viên (Admin)",
            tierBadge = "Premium",
            roleBadge = "Admin",
            statusBadge = null,
            email = "admin@grandsoniq.demo",
            password = DEMO_PASSWORD,
            description = "Toàn quyền quản trị hệ thống, gán role & khóa tài khoản"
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
            description = "Test tài khoản bị khóa · Chặn mọi thao tác & yêu cầu hỗ trợ",
            isRestricted = true
        )
    )
}
