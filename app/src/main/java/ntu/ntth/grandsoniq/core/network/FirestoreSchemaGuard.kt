package ntu.ntth.grandsoniq.core.network

/**
 * Ngoại lệ bắn ra khi có mã nguồn cố tình ghi dữ liệu lên Firestore với tên trường không đúng chuẩn `snake_case`
 * (ví dụ: lệch sang `camelCase`).
 */
class SnakeCaseViolationException(
    val targetPath: String,
    val invalidKeys: List<String>
) : IllegalArgumentException(
    "Không cho phép chỉnh sửa DB tại '$targetPath': phát hiện trường lệch định dạng sang camelCase (${invalidKeys.joinToString(", ")}). " +
        "Hệ thống bắt buộc dùng chuẩn snake_case."
)

/**
 * Bộ bảo vệ định dạng `snake_case` trước khi ghi dữ liệu lên Cloud Firestore.
 */
object FirestoreSchemaGuard {

    private val SNAKE_CASE_KEY_REGEX = Regex("^[a-z][a-z0-9_]*(\\.[a-z0-9_]+)*$")

    /**
     * Các map có key động là UID hoặc key con hệ thống (ví dụ `member_roles.<uid>`, `members.<uid>`, `details`).
     */
    private val DYNAMIC_MAP_CONTAINER_KEYS = setOf("details", "members", "member_roles")

    /**
     * Trả về danh sách tên trường bị lệch định dạng (ví dụ `camelCase`) trong payload ghi Firestore.
     */
    fun findInvalidKeys(
        payload: Map<String, Any?>,
        prefix: String = ""
    ): List<String> {
        val invalid = mutableListOf<String>()
        for ((key, value) in payload) {
            val fullKey = if (prefix.isEmpty()) key else "$prefix.$key"
            if (!SNAKE_CASE_KEY_REGEX.matches(key)) {
                invalid += fullKey
            }
            if (value is Map<*, *> && key !in DYNAMIC_MAP_CONTAINER_KEYS) {
                @Suppress("UNCHECKED_CAST")
                val nested = value.entries.mapNotNull { (k, v) ->
                    (k as? String)?.let { it to v }
                }.toMap()
                invalid += findInvalidKeys(nested, fullKey)
            }
        }
        return invalid.distinct()
    }

    /**
     * Kiểm tra và chặn ngay thao tác ghi DB nếu payload chứa bất kỳ key `camelCase` nào.
     *
     * @throws SnakeCaseViolationException nếu có trường không tuân thủ `snake_case`.
     */
    fun <T : Any?> assertSnakeCasePayload(
        payload: Map<String, T>,
        targetPath: String
    ): Map<String, T> {
        val badKeys = findInvalidKeys(payload)
        if (badKeys.isNotEmpty()) {
            throw SnakeCaseViolationException(targetPath = targetPath, invalidKeys = badKeys)
        }
        return payload
    }
}
