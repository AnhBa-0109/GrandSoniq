package ntu.ntth.grandsoniq.core.model

data class Playlist(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val coverUrl: String = "",
    val category: String = "user",
    val songIds: List<String> = emptyList(),
    val isPublic: Boolean = true,
    val isCollaborative: Boolean = false,
    val collaboratorIds: List<String> = emptyList(),
    val memberRoles: Map<String, String> = emptyMap(),
    val version: Long = 0L,
    val updatedAt: Long = 0L,
    val lastEditedBy: String = "",
    val createdAt: Long = 0L
) {
    /** Playlist do người dùng tự tạo (cá nhân) thay vì playlist biên tập của hệ thống. */
    val isPersonalUserPlaylist: Boolean
        get() = category.trim().ifBlank { "user" }.equals("user", ignoreCase = true)

    /** Chỉ playlist công khai do hệ thống/biên tập phát hành mới được hiển thị ở Trang chủ. */
    val isCuratedForHome: Boolean
        get() = isPublic && !isPersonalUserPlaylist
}
