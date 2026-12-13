package ntu.ntth.grandsoniq.feature.social.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.feature.social.data.LyricLine
import ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna
import ntu.ntth.grandsoniq.ui.theme.BrowseDesign

private val BgDark = Color(0xFF101311)
private val CardDark = Color(0xFF191E1B)
private val NeonAccent = BrowseDesign.Lime
private val TextMain = Color(0xFFF3F5EF)
private val TextSub = Color(0xFFB2BBB4)

// ==================== 1. MUSIC DNA / WRAPPED TUẦN ====================

@Composable
internal fun MusicDnaCard(
    dna: WeeklyMusicDna,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val weekLabel = dna.weekKey.ifBlank { stringResource(R.string.social_this_week) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BrowseDesign.Surface1)
            .border(1.dp, BrowseDesign.Border, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(stringResource(R.string.social_dna_card_header, weekLabel), color = NeonAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.social_dna_card_title), color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    val shareText = buildString {
                        appendLine(resources.getString(R.string.social_dna_share_title, weekLabel))
                        appendLine(
                            resources.getString(
                                R.string.social_dna_share_top_artists,
                                dna.topArtists.joinToString().ifBlank { resources.getString(R.string.social_dna_updating) }
                            )
                        )
                        appendLine(resources.getString(R.string.social_dna_share_peak_hour, dna.peakHourLabel))
                        appendLine(resources.getString(R.string.social_dna_share_compat, dna.friendCompatibilityPercent))
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, resources.getString(R.string.social_dna_share_chooser)))
                },
                border = BorderStroke(1.dp, NeonAccent),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(stringResource(R.string.social_share), color = NeonAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DnaStatBox(stringResource(R.string.social_dna_stat_peak), dna.peakHourLabel, Modifier.weight(1f))
            DnaStatBox(stringResource(R.string.social_dna_stat_compat), "${dna.friendCompatibilityPercent}%", Modifier.weight(1f))
            DnaStatBox(stringResource(R.string.social_dna_stat_plays), stringResource(R.string.social_dna_stat_plays_value, dna.totalValidPlays), Modifier.weight(1f))
        }

        Text(
            text = stringResource(
                R.string.social_dna_top_artists_line,
                dna.topArtists.joinToString(" • ").ifBlank { stringResource(R.string.social_dna_unlock_hint) }
            ),
            color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Medium
        )
        if (dna.topGenres.isNotEmpty()) {
            Text(
                text = stringResource(R.string.social_dna_top_genres_line, dna.topGenres.joinToString(" • ")),
                color = TextSub, fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun DnaStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier.clip(shape).background(BrowseDesign.Surface2)
            .border(1.dp, BrowseDesign.Border, shape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = TextSub, fontSize = 11.sp)
        Text(value, color = NeonAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

// ==================== 2. LYRIC CARD TỶ LỆ 9:16 ====================

@Composable
internal fun LyricCardCreatorSheet(
    songId: String,
    songTitle: String,
    artistName: String,
    coverUrl: String = "",
    albumPrimaryColor: Color = Color(0xFF6B66BA),
    allLyricLines: List<String>,
    activeLyricIndex: Int = -1,
    initialMode: LyricCardMode = LyricCardMode.LYRICS,
    onDismiss: () -> Unit
) {
    LyricCardShareSheet(
        songId = songId,
        songTitle = songTitle,
        artistName = artistName,
        coverUrl = coverUrl,
        albumPrimaryColor = albumPrimaryColor,
        allLyricLines = allLyricLines,
        activeLyricIndex = activeLyricIndex,
        initialMode = initialMode,
        onDismiss = onDismiss
    )
}
// ==================== 3. KARAOKE CHẠY CHỮ TỪNG TỪ ====================
@Composable
internal fun KaraokeLyricsView(
    lines: List<LyricLine>,
    currentPositionMs: Long,
    onSeekToLine: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 24.dp, horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(lines) { line ->
            val isActiveLine = currentPositionMs in line.startMs..line.endMs
            if (isActiveLine && line.hasWordSync) {
// Chế độ chạy chữ từng từ (Word-by-word)
                val annotated = buildAnnotatedString {
                    line.words.forEachIndexed { index, w ->
                        val sung = currentPositionMs >= w.startMs
                        withStyle(
                            SpanStyle(
                                color = if (sung) NeonAccent else Color.White.copy(alpha = 0.45f),
                                fontWeight = if (sung) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        ) {
                            append(w.word)
                        }
                        if (index < line.words.lastIndex) append(" ")
                    }
                }
                Text(
                    text = annotated,
                    fontSize = 22.sp,
                    lineHeight = 30.sp,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth().clickable { onSeekToLine(line.startMs) }
                )
            } else {
// Fallback tự động về highlight từng dòng khi không có timestamp từng từ
                Text(
                    text = line.text,
                    color = if (isActiveLine) NeonAccent else TextSub.copy(alpha = 0.65f),
                    fontSize = if (isActiveLine) 21.sp else 17.sp,
                    lineHeight = 28.sp,
                    fontWeight = if (isActiveLine) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth().clickable { onSeekToLine(line.startMs) }
                )
            }
        }
    }
}
