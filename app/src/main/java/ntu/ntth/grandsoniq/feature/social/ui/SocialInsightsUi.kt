package ntu.ntth.grandsoniq.feature.social.ui

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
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
import ntu.ntth.grandsoniq.feature.social.data.MusicDnaRepository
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
    var lastWeek by remember { mutableStateOf(false) }
    val previous by produceState<WeeklyMusicDna?>(null) {
        value = MusicDnaRepository().getWeeklyMusicDna(weekOffset = -1).getOrNull()
    }
    val shown = if (lastWeek) previous ?: WeeklyMusicDna(weekKey = "") else dna
    val hasData = shown.totalValidPlays > 0
    val panel = RoundedCornerShape(18.dp)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Music DNA", color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Tuần này", true to "Tuần trước").forEach { (value, label) ->
                val on = lastWeek == value
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (on) NeonAccent else BrowseDesign.Surface2)
                        .selectable(selected = on, onClick = { lastWeek = value })
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (on) BgDark else TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        // Khối chính: số phút nghe, vân sóng gợi rãnh đĩa than
        Column(
            Modifier.fillMaxWidth().clip(panel).background(Color(0xFF2B3324))
                .drawBehind {
                    repeat(9) {
                        drawCircle(
                            NeonAccent.copy(alpha = 0.14f),
                            radius = (it + 1) * 14.dp.toPx(),
                            center = Offset(size.width * 0.9f, size.height * 0.42f),
                            style = Stroke(1.dp.toPx())
                        )
                    }
                }
                .padding(18.dp)
        ) {
            Text("Nhịp điệu của bạn", color = NeonAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("${shown.totalListeningMinutes}", color = NeonAccent, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
            Text("phút nghe nhạc", color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                if (hasData) "${shown.totalValidPlays} lượt nghe" else "Nghe một bài ít nhất 30 giây để bắt đầu thống kê.",
                color = TextSub, fontSize = 12.sp
            )
        }
        if (!hasData) return@Column
        val before = previous
        if (!lastWeek && before != null && before.totalValidPlays > 0) {
            val diff = shown.totalListeningMinutes - before.totalListeningMinutes
            val fresh = shown.topArtists - before.topArtists.toSet()
            Text(
                (if (diff >= 0) "Nhiều hơn tuần trước $diff phút." else "Ít hơn tuần trước ${-diff} phút.") +
                    if (fresh.isEmpty()) "" else " Mới trong top: ${fresh.joinToString()}.",
                color = TextMain, fontSize = 13.sp
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DnaStatBox("Nghệ sĩ", shown.topArtists.firstOrNull() ?: "Chưa có", Modifier.weight(1f))
            DnaStatBox("Thể loại", shown.topGenres.firstOrNull() ?: "Chưa có", Modifier.weight(1f))
            DnaStatBox("Giờ nghe", shown.peakHourLabel, Modifier.weight(1f))
        }
        Button(
            onClick = {
                val text = "Music DNA của mình: ${shown.totalListeningMinutes} phút nghe, " +
                    "nghệ sĩ ${shown.topArtists.joinToString()}, giờ nghe ${shown.peakHourLabel}."
                val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.startActivity(Intent.createChooser(intent, "Chia sẻ tổng kết"))
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonAccent, contentColor = BgDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Chia sẻ tổng kết", fontWeight = FontWeight.Bold) }
        if (shown.genreShares.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(panel).background(BrowseDesign.Surface1).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Thể loại đã nghe", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                shown.genreShares.forEach { (genre, percent) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(genre, color = TextMain, fontSize = 12.sp)
                            Text("$percent%", color = TextMain, fontSize = 12.sp)
                        }
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(BrowseDesign.Surface2)) {
                            Box(Modifier.fillMaxWidth(percent / 100f).fillMaxHeight().background(NeonAccent))
                        }
                    }
                }
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MusicDnaSheet(dna: WeeklyMusicDna, onDismiss: () -> Unit) {
    // Lấy số liệu mới mỗi lần mở
    val latest by produceState(dna) {
        value = MusicDnaRepository().getWeeklyMusicDna().getOrNull() ?: dna
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrowseDesign.Background,
        dragHandle = null,
        shape = RoundedCornerShape(0.dp)
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp).navigationBarsPadding()
        ) {
            JamTopBar("Âm nhạc kết nối", onDismiss, showMore = false)
            MusicDnaCard(latest)
        }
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
