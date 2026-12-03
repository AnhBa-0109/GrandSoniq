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
)
