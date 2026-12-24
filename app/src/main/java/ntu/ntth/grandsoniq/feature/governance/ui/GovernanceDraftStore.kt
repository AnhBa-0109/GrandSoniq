package ntu.ntth.grandsoniq.feature.governance.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.model.SongArtistCredit
import ntu.ntth.grandsoniq.core.model.SongArtistRole
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqAccent
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqError
import org.json.JSONArray
import org.json.JSONObject

/**
 * Helper dùng chung cho cơ chế sticky draft cache (SharedPreferences) ở các bảng quản trị
 * (Artist, Publisher, Editor) và hiển thị tên tệp picked thực tế.
 */
internal object GovernanceDraftStore {
    const val PREFS_PUBLISHER = "publisher_studio_drafts"
    const val PREFS_EDITOR = "editor_studio_drafts"

    fun readJson(context: Context, prefsName: String, key: String): JSONObject? {
        if (key.isBlank()) return null
        val raw = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .getString(key, null)
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    fun writeJson(context: Context, prefsName: String, key: String, obj: JSONObject) {
        if (key.isBlank()) return
        runCatching {
            context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                .edit()
                .putString(key, obj.toString())
                .apply()
        }
    }

    fun clear(context: Context, prefsName: String, key: String) {
        if (key.isBlank()) return
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .edit()
            .remove(key)
            .apply()
    }

    fun JSONObject.optStringList(name: String): List<String> {
        val arr = optJSONArray(name) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    fun JSONObject.optCreditsList(name: String): List<SongArtistCredit> {
        val arr = optJSONArray(name) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val aid = obj.optString("artist_id").trim()
                if (aid.isEmpty()) continue
                val roleKey = obj.optString("role")
                val role = SongArtistRole.entries.firstOrNull { it.key == roleKey } ?: SongArtistRole.FEATURED
                add(SongArtistCredit(artistId = aid, role = role, position = obj.optInt("position", i + 1)))
            }
        }
    }

    fun creditsToJsonArray(credits: List<SongArtistCredit>): JSONArray {
        val arr = JSONArray()
        credits.forEach { credit ->
            arr.put(
                JSONObject().apply {
                    put("artist_id", credit.artistId)
                    put("role", credit.role.key)
                    put("position", credit.position)
                }
            )
        }
        return arr
    }
}

internal fun queryGovernancePickedDisplayName(context: Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
            } else {
                null
            }
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()

@Composable
internal fun GovernanceRestoredDraftBanner(
    onClearDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(GrandSoniqAccent.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.gov_draft_restored_hint),
            color = GrandSoniqAccent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClearDraft) {
            Text(
                text = stringResource(R.string.gov_draft_clear_btn),
                color = GrandSoniqError,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
