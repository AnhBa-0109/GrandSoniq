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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ntu.ntth.grandsoniq.feature.social.data.LyricLine
import ntu.ntth.grandsoniq.feature.social.data.WeeklyMusicDna

private val BgDark = Color(0xFF101311)
private val CardDark = Color(0xFF191E1B)
private val LineDark = Color(0xFF343D36)
private val NeonAccent = Color(0xFFD5F47A)
private val TextMain = Color(0xFFF3F5EF)
private val TextSub = Color(0xFFB2BBB4)

// ==================== 1. MUSIC DNA / WRAPPED TUẦN ====================

@Composable
internal fun MusicDnaCard(
    dna: WeeklyMusicDna,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF233022), Color(0xFF161B18))
                )
            )
            .border(1.dp, NeonAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("MUSIC DNA • ${dna.weekKey}", color = NeonAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Tổng kết gu nhạc tuần này", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    val shareText = buildString {
                        appendLine("🧬 Music DNA tuần ${dna.weekKey} trên GrandSoniq:")
                        appendLine("• Nghệ sĩ nghe nhiều: ${dna.topArtists.joinToString().ifBlank { "Đang cập nhật" }}")
                        appendLine("• Khung giờ vàng: ${dna.peakHourLabel}")
                        appendLine("• Hợp gu cộng đồng: ${dna.friendCompatibilityPercent}%")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Chia sẻ Music DNA"))
                },
                border = BorderStroke(1.dp, NeonAccent),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("Chia sẻ", color = NeonAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DnaStatBox("Khung giờ vàng", dna.peakHourLabel, Modifier.weight(1f))
            DnaStatBox("Hợp gu bạn bè", "${dna.friendCompatibilityPercent}%", Modifier.weight(1f))
            DnaStatBox("Lượt nghe chuẩn", "${dna.totalValidPlays} bài", Modifier.weight(1f))
        }

        Text(
            text = "Top nghệ sĩ: ${dna.topArtists.joinToString(" • ").ifBlank { "Nghe thêm bài (>=30s) để mở khóa" }}",
            color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Medium
        )
        if (dna.topGenres.isNotEmpty()) {
            Text(
                text = "Thể loại nổi bật: ${dna.topGenres.joinToString(" • ")}",
                color = TextSub, fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun DnaStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(BgDark.copy(alpha = 0.7f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = TextSub, fontSize = 11.sp)
        Text(value, color = NeonAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

// ==================== 2. LYRIC CARD TỶ LỆ 9:16 ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricCardCreatorSheet(
    songId: String,
    songTitle: String,
    artistName: String,
    albumPrimaryColor: Color = Color(0xFF2D4635),
    allLyricLines: List<String>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedIndices by remember { mutableStateOf(setOf(0)) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = BgDark) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Tạo Lyric Card (9:16)", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Chọn từ 1 đến 4 dòng lời yêu thích (${selectedIndices.size}/4)", color = TextSub, fontSize = 12.sp)

            // Khung xem trước tỷ lệ 9:16 phối màu theo bìa album
            Box(
                modifier = Modifier
                    .width(210.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(albumPrimaryColor, Color(0xFF121614))
                        )
                    )
                    .border(1.dp, NeonAccent.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("GRANDSONIQ", color = NeonAccent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)

                    val chosenText = selectedIndices.sorted()
                        .mapNotNull { allLyricLines.getOrNull(it) }
                        .joinToString("\n")
                        .ifBlank { "Chọn lời bài hát bên dưới..." }

                    Text(
                        text = "“$chosenText”",
                        color = Color.White,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Column {
                        Text(songTitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(artistName, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                    }
                }
            }

            // Danh sách chọn tối đa 4 dòng lời
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp)) {
                items(allLyricLines.indices.toList()) { idx ->
                    val isSelected = idx in selectedIndices
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) NeonAccent.copy(alpha = 0.18f) else CardDark)
                            .clickable {
                                selectedIndices = when {
                                    isSelected -> selectedIndices - idx
                                    selectedIndices.size < 4 -> selectedIndices + idx
                                    else -> selectedIndices
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = allLyricLines[idx],
                            color = if (isSelected) NeonAccent else TextMain,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) Text("✓", color = NeonAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Button(
                onClick = {
                    val chosenText = selectedIndices.sorted()
                        .mapNotNull { allLyricLines.getOrNull(it) }
                        .joinToString("\n")
                    val deepLink = "grandsoniq://track/$songId"
                    val sharePayload = "“$chosenText”\n— $songTitle ($artistName)\nNghe ngay tại: $deepLink"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, sharePayload)
                    }
                    context.startActivity(Intent.createChooser(intent, "Chia sẻ Lyric Card"))
                },
                enabled = selectedIndices.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonAccent, contentColor = BgDark),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Chia sẻ thẻ lời bài hát", fontWeight = FontWeight.Bold)
            }
        }
    }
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
