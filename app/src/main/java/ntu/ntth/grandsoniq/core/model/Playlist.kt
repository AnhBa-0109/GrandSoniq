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
    val createdAt: Long = 0L,
    val accessVersion: Long = 0L,
    val friendsOnly: Boolean = false
) {
    /** Playlist do người dùng tự tạo (cá nhân) thay vì playlist biên tập / AI tự phối của hệ thống. */
    val isPersonalUserPlaylist: Boolean
        get() = category.trim().ifBlank { "user" }.equals("user", ignoreCase = true)

    /** Playlist được AI hoặc bộ phối tự động của hệ thống tạo ra (không phải playlist cá nhân). */
    val isAiGeneratedPlaylist: Boolean
        get() = category.trim().lowercase() in AI_CATEGORIES

    /** Playlist thuộc nhóm hệ thống / biên tập / AI tự phối (tách biệt với playlist cá nhân). */
    val isSystemOrAiPlaylist: Boolean
        get() = !isPersonalUserPlaylist

    /** Chỉ playlist công khai do hệ thống/biên tập/AI phát hành mới được hiển thị ở Trang chủ. */
    val isCuratedForHome: Boolean
        get() = isPublic && !isPersonalUserPlaylist

    companion object {
        private val AI_CATEGORIES = setOf("ai", "ai_mix", "daily_mix", "auto_mix")
    }
}
