package ntu.ntth.grandsoniq.core.model

/**
 * Album âm nhạc (Firestore collection: `albums`).
 * Dùng `toAlbumSafe()` trong `core.network.FirestoreMappers` khi đọc từ Firestore để tránh lỗi `Timestamp -> Long`.
 * Liên kết nghệ sĩ chính qua `artist_id` và đơn vị phát hành qua `publisher_id`.
 */
data class Album(
    val id: String = "",
    val title: String = "",
    val titleLowercase: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val publisherId: String = "",
    val coverUrl: String = "",
    val songIds: List<String> = emptyList(),
    val releaseDate: Long = 0L,
    val moderationStatus: ModerationStatus = ModerationStatus.APPROVED,
    val submittedByUid: String = "",
    val reviewedBy: String = "",
    val reviewedAt: Long? = null,
    val reviewNote: String = "",
    val createdAt: Long = 0L,
    val publisher: Publisher? = null,
    val tracks: List<Song> = emptyList()
) {
    val isPubliclyApproved: Boolean
        get() = moderationStatus == ModerationStatus.APPROVED
}
