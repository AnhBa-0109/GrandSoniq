package ntu.ntth.grandsoniq.feature.media.data

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Một dòng lời bài hát. [timeMs] = -1L nếu là lời thuần (không có timestamp LRC).
 */
data class WordTimestamp(
    val word: String,
    val startMs: Long,
    val endMs: Long
)
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val words: List<WordTimestamp> = emptyList()
) {
    val hasWordSync: Boolean get() = words.isNotEmpty()
}

/**
 * Repository phân tích lời bài hát dạng LRC hoặc văn bản thường và tra cứu dòng đang hát.
 */
@Singleton
class LyricsRepository @Inject constructor() {

    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val metadataTagRegex = Regex("""^\[[a-zA-Z]+:.*]$""")

    /**
     * Chuyển đổi chuỗi [rawLyrics] thành danh sách [LyricLine] đã sắp xếp theo thời gian tăng dần.
     * Hỗ trợ nhiều timestamp trên cùng một dòng (ví dụ `[00:12.00][01:05.50]Điệp khúc`).
     * Nếu không tìm thấy timestamp LRC hợp lệ, fallback về lời thường với `timeMs = -1L`.
     */
    fun parseLyrics(rawLyrics: String?): List<LyricLine> {
        if (rawLyrics.isNullOrBlank()) return emptyList()

        val normalized = rawLyrics
            .replace("\r\n", "\n")
            .replace("\\n", "\n")
            .trim()
        if (normalized.isBlank()) return emptyList()

        val timedLines = mutableListOf<LyricLine>()
        val untimedLines = mutableListOf<LyricLine>()

        normalized.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = timestampRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (!metadataTagRegex.matches(trimmed)) {
                    untimedLines += LyricLine(timeMs = UNTIMED_LINE_MS, text = trimmed)
                }
                return@forEach
            }

            val cleanText = timestampRegex.replace(trimmed, "").trim()
            if (cleanText.isEmpty()) return@forEach

            matches.forEach { match ->
                val timeMs = parseTimestampMs(
                    minutesText = match.groupValues[1],
                    secondsText = match.groupValues[2],
                    fractionText = match.groupValues[3]
                )
                if (timeMs != null) {
                    val (displayLine, wordList) = parseWordsInLine(cleanText, timeMs)
                    timedLines += LyricLine(timeMs = timeMs, text = displayLine, words = wordList)
                }
            }
        }

        return if (timedLines.isNotEmpty()) {
            timedLines.sortedBy { it.timeMs }
        } else {
            untimedLines
        }
    }

    /**
     * Kiểm tra danh sách lời có hỗ trợ đồng bộ karaoke theo thời gian hay không.
     */
    fun isSyncedLyrics(lines: List<LyricLine>): Boolean =
        lines.any { it.timeMs >= 0L }

    /**
     * Trả về chỉ số dòng lời đang hát tại [positionMs], hoặc -1 nếu lời chưa bắt đầu / không có timestamp.
     */
    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || !isSyncedLyrics(lines)) return -1
        var low = 0
        var high = lines.lastIndex
        var activeIndex = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            val midTime = lines[mid].timeMs
            if (midTime in 0L..positionMs) {
                activeIndex = mid
                low = mid + 1
            } else if (midTime > positionMs) {
                high = mid - 1
            } else {
                low = mid + 1
            }
        }
        return activeIndex
    }

    private fun parseTimestampMs(
        minutesText: String,
        secondsText: String,
        fractionText: String
    ): Long? {
        val minutes = minutesText.toLongOrNull() ?: return null
        val seconds = secondsText.toLongOrNull() ?: return null
        if (seconds >= 60L) return null

        val millis = when (fractionText.length) {
            0 -> 0L
            1 -> (fractionText.toLongOrNull() ?: return null) * 100L
            2 -> (fractionText.toLongOrNull() ?: return null) * 10L
            else -> fractionText.take(3).toLongOrNull() ?: return null
        }

        return (minutes * 60_000L) + (seconds * 1_000L) + millis
    }
    private val wordTimestampRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>([^<]+)""")

    private fun parseWordsInLine(rawContent: String, lineStartMs: Long): Pair<String, List<WordTimestamp>> {
        val wordMatches = wordTimestampRegex.findAll(rawContent).toList()
        if (wordMatches.isEmpty()) {
            return rawContent.trim() to emptyList()
        }

        val parsedWords = mutableListOf<WordTimestamp>()
        val cleanTextBuilder = StringBuilder()

        wordMatches.forEachIndexed { idx, match ->
            val startMs = parseTimestampMs(
                minutesText = match.groupValues[1],
                secondsText = match.groupValues[2],
                fractionText = match.groupValues[3]
            ) ?: lineStartMs
            val wordText = match.groupValues[4].trim()
            if (wordText.isNotEmpty()) {
                if (cleanTextBuilder.isNotEmpty()) cleanTextBuilder.append(' ')
                cleanTextBuilder.append(wordText)
                parsedWords += WordTimestamp(
                    word = wordText,
                    startMs = startMs,
                    endMs = startMs + 600L // Sẽ cập nhật lại bằng startMs của từ kế tiếp
                )
            }
        }

        // Cập nhật endMs của từng từ khớp liền mạch với startMs của từ tiếp theo
        val finalizedWords = parsedWords.mapIndexed { i, w ->
            val nextStart = parsedWords.getOrNull(i + 1)?.startMs ?: (w.startMs + 800L)
            w.copy(endMs = nextStart)
        }
        return cleanTextBuilder.toString() to finalizedWords
    }

    companion object {
        const val UNTIMED_LINE_MS = -1L
    }
}
