package ntu.ntth.grandsoniq.feature.social.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import ntu.ntth.grandsoniq.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal class MusicDnaRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val currentUid: String? get() = auth.currentUser?.uid

    private fun currentWeekKey(weekOffset: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.WEEK_OF_YEAR, weekOffset)
        val year = cal.weekYear
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%d-W%02d", year, week)
    }

    /**
     * Chỉ ghi nhận lượt nghe khi:
     * 1. Thời gian phát thực tế >= 30.000ms (30 giây)
     * 2. Không bật chế độ Nghe riêng tư (isPrivateListening == false)
     */
    suspend fun recordValidPlayIfEligible(
        songId: String,
        artistName: String,
        genre: String,
        actualPlayedMs: Long,
        knownPrivateListening: Boolean? = null
    ): Result<Boolean> = runCatching {
        val myUid = currentUid ?: return@runCatching false
        if (actualPlayedMs < 30_000L) return@runCatching false

        val userRef = db.collection("users").document(myUid)
        val userSnap = if (knownPrivateListening == null) userRef.get().await() else null
        val isPrivate = knownPrivateListening
            ?: (userSnap?.getBoolean("is_private_listening") ?: (userSnap?.getBoolean("isPrivateListening") == true))
        if (isPrivate) {
            return@runCatching false
        }

        val weekKey = currentWeekKey()
        val hour = SimpleDateFormat("HH", Locale.US).format(Date())
        val weeklyRef = userRef.collection("weeklyDna").document(weekKey)

        db.runBatch { batch ->
            batch.set(
                userRef,
                mapOf(
                    "listened_track_count" to FieldValue.increment(1),
                    "total_views" to FieldValue.increment(1),
                    "top_artists" to FieldValue.arrayUnion(artistName),
                    "recent_song_ids" to FieldValue.arrayUnion(songId)
                ),
                SetOptions.merge()
            )
            batch.set(
                weeklyRef,
                mapOf(
                    "weekKey" to weekKey,
                    "totalValidPlays" to FieldValue.increment(1),
                    "totalListeningMs" to FieldValue.increment(actualPlayedMs),
                    "artistCounts" to mapOf(artistName to FieldValue.increment(1)),
                    "genreCounts" to mapOf(genre to FieldValue.increment(1)),
                    "hourCounts" to mapOf(hour to FieldValue.increment(1))
                ),
                SetOptions.merge()
            )
        }.await()

        true
    }

    suspend fun getWeeklyMusicDna(friendTopArtists: Set<String> = emptySet(), weekOffset: Int = 0): Result<WeeklyMusicDna> = runCatching {
        val myUid = currentUid ?: throw LocalizedSocialException(
            messageRes = R.string.social_err_not_signed_in,
            fallbackMessage = "Chưa đăng nhập"
        )
        val weekKey = currentWeekKey(weekOffset)
        val snap = db.collection("users").document(myUid)
            .collection("weeklyDna").document(weekKey).get().await()

        if (!snap.exists()) {
            return@runCatching WeeklyMusicDna(weekKey = weekKey)
        }

        val plays = (snap.getLong("totalValidPlays") ?: 0L).toInt()
        val totalMin = ((snap.getLong("totalListeningMs") ?: 0L) / 60_000L).toInt()

        val artistMap = (snap.get("artistCounts") as? Map<*, *>)
            ?.mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toLong() ?: 0L) } }
            ?.sortedByDescending { it.second }.orEmpty()

        val genreMap = (snap.get("genreCounts") as? Map<*, *>)
            ?.mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toLong() ?: 0L) } }
            ?.sortedByDescending { it.second }.orEmpty()

        val peakHour = (snap.get("hourCounts") as? Map<*, *>)
            ?.mapNotNull { (k, v) -> (k as? String)?.let { it to ((v as? Number)?.toLong() ?: 0L) } }
            ?.maxByOrNull { it.second }?.first?.toIntOrNull() ?: 21

        val topArtists = artistMap.take(3).map { it.first }
        val topGenres = genreMap.take(3).map { it.first }

        val matchPercent = if (friendTopArtists.isEmpty() || topArtists.isEmpty()) 82
        else {
            val common = topArtists.toSet().intersect(friendTopArtists).size
            ((common.toDouble() / topArtists.size) * 50 + 48).toInt().coerceIn(48, 99)
        }

        WeeklyMusicDna(
            weekKey = weekKey,
            totalValidPlays = plays,
            totalListeningMinutes = totalMin,
            topArtists = topArtists,
            topGenres = topGenres,
            peakHourLabel = String.format(Locale.US, "%02d:00 - %02d:00", peakHour, (peakHour + 2) % 24),
            friendCompatibilityPercent = matchPercent,
            genreShares = genreMap.sumOf { it.second }.let { total ->
                if (total <= 0L) emptyList()
                else genreMap.take(3).map { it.first to (it.second * 100 / total).toInt() }
            }
        )
    }
}
