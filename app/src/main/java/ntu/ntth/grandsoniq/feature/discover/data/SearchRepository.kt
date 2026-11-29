package ntu.ntth.grandsoniq.feature.discover.data

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import java.text.Normalizer
import java.util.regex.Pattern

internal class SearchRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun search(rawQuery: String): Task<List<QuerySnapshot>> {
        val songsTask = firestore.collection("songs")
            .limit(100)
            .get(Source.DEFAULT)

        val artistsTask = firestore.collection("artists")
            .limit(50)
            .get(Source.DEFAULT)

        val albumsTask = firestore.collection("albums")
            .limit(50)
            .get(Source.DEFAULT)

        val playlistsTask = firestore.collection("playlists")
            .limit(50)
            .get(Source.DEFAULT)

        return Tasks.whenAllSuccess(songsTask, artistsTask, albumsTask, playlistsTask)
    }

    fun normalizeKeyword(input: String): String {
        val temp = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
        val pattern = Pattern.compile("\\p{InCombiningDiacriticalMarks}+")
        return pattern.matcher(temp).replaceAll("").replace("đ", "d")
    }
}
