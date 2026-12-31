package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.feature.social.data.FriendProfile
import ntu.ntth.grandsoniq.feature.social.data.SocialRepository
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign
import java.text.Collator
import java.util.Locale

internal data class CollabPlaylistItem(
    val id: String,
    val name: String,
    val coverUrl: String,
    val ownerId: String,
    val memberCount: Int,
    val owner: FriendProfile? = null
)

internal data class CollabPlaylists(
    val items: List<CollabPlaylistItem> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false
) {
    /** Tối đa 3 chủ phòng có phòng đông thành viên nhất (hạng vàng, bạc, đồng). */
    val topOwners: List<CollabPlaylistItem>
        get() = items.sortedByDescending { it.memberCount }.distinctBy { it.ownerId }.take(3)
}

/** Playlist mình làm chủ hoặc cộng tác, có từ 2 người trở lên, xếp A → Z. */
internal suspend fun loadCollabPlaylists(uid: String): CollabPlaylists = coroutineScope {
    val playlists = FirebaseFirestore.getInstance().collection("playlists")
    suspend fun fetch(query: Query) = runCatching { query.get().await().documents }

    val owned = fetch(playlists.whereEqualTo("owner_id", uid))
    val legacy = fetch(playlists.whereEqualTo("ownerId", uid))
    val joined = fetch(playlists.whereArrayContains("collaborator_ids", uid))
    val items = listOf(owned, legacy, joined)
        .flatMap { it.getOrDefault(emptyList()) }
        .distinctBy { it.id }
        .mapNotNull(::toCollabItem)
        .filter { it.memberCount >= 2 }

    val repository = SocialRepository()
    val owners = items.map { it.ownerId }.distinct()
        .map { id -> async { id to runCatching { repository.loadPerson(id) }.getOrNull() } }
        .awaitAll().toMap()
    val collator = Collator.getInstance(Locale.forLanguageTag("vi-VN"))

    CollabPlaylists(
        items = items.map { it.copy(owner = owners[it.ownerId]) }
            .sortedWith { a, b -> collator.compare(a.name, b.name) },
        loading = false,
        failed = owned.isFailure || joined.isFailure
    )
}

private fun toCollabItem(doc: DocumentSnapshot): CollabPlaylistItem? {
    fun text(vararg keys: String) =
        keys.firstNotNullOfOrNull { doc.getString(it)?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()

    val ownerId = text("owner_id", "ownerId")
    if (ownerId.isEmpty()) return null
    val members = (doc.get("members") as? Map<*, *>)?.keys?.filterIsInstance<String>().orEmpty()
    val collaborators = (doc.get("collaborator_ids") as? List<*>)?.filterIsInstance<String>().orEmpty()
    return CollabPlaylistItem(
        id = doc.id,
        name = text("name", "title").ifEmpty { "Playlist" },
        coverUrl = text("cover_url", "coverUrl", "image_url"),
        ownerId = ownerId,
        memberCount = (members + collaborators + ownerId).toSet().size
    )
}

private val RankColors = listOf(Color(0xFFFFD54A), Color(0xFFD5DBE3), Color(0xFFCD8B52))

@Composable
internal fun TopOwnerAvatars(owners: List<CollabPlaylistItem>) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        owners.forEachIndexed { index, item ->
            Box(Modifier.border(2.dp, RankColors[index], CircleShape).padding(3.dp)) {
                FriendAvatar(item.owner?.avatarUrl.orEmpty(), 30.dp)
            }
        }
    }
}

@Composable
internal fun CollabPlaylistsScreen(
    state: CollabPlaylists,
    onBack: () -> Unit,
    onPlaylist: (String) -> Unit,
    onOwner: (String) -> Unit,
    onManage: (() -> Unit)?
) {
    FriendSubHeader("Playlist cộng tác", onBack)
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onManage != null) item {
            TextButton(onClick = onManage) { Text("Quản lý playlist", color = BrowseDesign.Lime) }
        }
        if (state.failed) item { FriendsMessage("Không tải được đầy đủ danh sách playlist.") }
        if (state.items.isEmpty()) item {
            FriendsMessage(if (state.loading) "Đang tải…" else "Chưa có playlist nào có từ 2 người tham gia.")
        }
        items(state.items, key = { it.id }) { item ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BrowseDesign.Surface1)
                    .clickable { onPlaylist(item.id) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)).background(BrowseDesign.Surface2),
                    contentAlignment = Alignment.Center
                ) {
                    Text("♪", color = BrowseDesign.Lime, fontSize = 22.sp)
                    AsyncImage(
                        model = item.coverUrl.ifBlank { null }, contentDescription = null,
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        item.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    // Bấm avatar hoặc tên chủ phòng để mở hồ sơ
                    Row(
                        Modifier.clickable { onOwner(item.ownerId) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FriendAvatar(item.owner?.avatarUrl.orEmpty(), 24.dp)
                        Text(
                            "Trưởng phòng: ${item.owner?.name ?: "Không rõ"}",
                            color = BrowseDesign.Muted, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("${item.memberCount} thành viên", color = BrowseDesign.Muted, fontSize = 12.sp)
                }
            }
        }
    }
}
