package ntu.ntth.grandsoniq.core.common

import java.text.Normalizer
import java.util.Locale

private val COMBINING_DIACRITICAL_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")

/**
 * Chuẩn hóa chuỗi tiếng Việt về chữ thường không dấu (đ -> d) để tìm kiếm và so khớp từ khóa.
 */
internal fun String.normalizeForMatching(): String {
    if (isBlank()) return ""
    val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
    return COMBINING_DIACRITICAL_MARKS.replace(normalized, "")
        .replace('đ', 'd')
        .replace('Đ', 'D')
        .lowercase(Locale.ROOT)
        .trim()
}
