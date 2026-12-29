package ntu.ntth.grandsoniq.feature.discover.data

import android.content.Context
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

internal class SearchHistory @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("grandsoniq_search_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun read(uid: String): List<String> = runCatching {
        gson.fromJson(prefs.getString("history_list_$uid", "[]"), Array<String>::class.java)
            .filterNot { it.isNullOrBlank() }.take(10)
    }.getOrDefault(emptyList())

    fun update(uid: String, transform: (List<String>) -> List<String>): List<String> {
        val next = transform(read(uid))
        val edit = prefs.edit()
        if (next.isEmpty()) edit.remove("history_list_$uid")
        else edit.putString("history_list_$uid", gson.toJson(next))
        edit.apply()
        return next
    }

    companion object {
        fun add(previous: List<String>, query: String): List<String> {
            val clean = query.trim()
            if (clean.isEmpty()) return previous
            return (listOf(clean) + previous.filterNot { it.equals(clean, ignoreCase = true) }).take(10)
        }
    }
}
