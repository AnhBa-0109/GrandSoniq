package ntu.ntth.grandsoniq.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class FirestoreSnakeCaseCodeGuardTest {

    @Test
    fun `runtime guard accepts snake_case payload and rejects camelCase DB edits with clear error`() {
        val valid = FirestoreSchemaGuard.assertSnakeCasePayload(
            mapOf(
                "user_id" to "u_1",
                "is_private_listening" to false,
                "current_song_id" to "song_1"
            ),
            "users/u_1"
        )
        assertEquals("u_1", valid["user_id"])

        try {
            FirestoreSchemaGuard.assertSnakeCasePayload(
                mapOf(
                    "user_id" to "u_1",
                    "displayName" to "Lệch chuẩn",
                    "isPrivateListening" to true
                ),
                "users/u_1"
            )
            fail("Phải chặn thao tác ghi chứa camelCase")
        } catch (ex: SnakeCaseViolationException) {
            val msg = ex.message.orEmpty()
            assertTrue("Thiếu thông báo cấm chỉnh sửa DB: $msg", msg.contains("Không cho phép chỉnh sửa DB"))
            assertTrue("Thiếu tên trường vi phạm: $msg", msg.contains("displayName") && msg.contains("isPrivateListening"))
        }
    }

    @Test
    fun `no Kotlin or Cloud Functions source writes camelCase keys to Firestore`() {
        val repoRoot = resolveRepoRoot()
        val kotlinMainDir = File(repoRoot, "app/src/main")
        val jsFiles = listOf(
            File(repoRoot, "functions/index.js"),
            File(repoRoot, "functions/notifications.js"),
            File(repoRoot, "scripts/firebase/seed_roles_demo.js")
        )

        val allowedLegacyTokens = listOf(
            "FieldValue.delete()",
            "weeklyDna",
            "weekKey",
            "totalValidPlays",
            "totalListeningMs",
            "artistCounts.",
            "genreCounts.",
            "hourCounts."
        )

        val kotlinKeyRegex = Regex("\"([a-z][a-zA-Z0-9]*[A-Z][a-zA-Z0-9]*)\"\\s+to\\b")
        val kotlinBracketRegex = Regex("\\[\\s*\"([a-z][a-zA-Z0-9]*[A-Z][a-zA-Z0-9]*)\"\\s*\\]\\s*=")
        val jsKeyRegex = Regex("^\\s*([a-z][a-zA-Z0-9]*[A-Z][a-zA-Z0-9]*)\\s*:")

        val violations = mutableListOf<String>()

        kotlinMainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                if (!text.contains(".collection(")) return@forEach
                val lines = text.lines()
                var contextCountdown = 0
                lines.forEachIndexed { idx, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                    if (Regex("(\\.(set|update)\\(|collection\\([^)]+\\)\\.document\\([^)]*\\)\\.(set|update)\\()").containsMatchIn(line) &&
                        !line.contains("JSONObject")
                    ) {
                        contextCountdown = 18
                    } else if (contextCountdown > 0) {
                        contextCountdown--
                    }
                    if (contextCountdown == 0) return@forEachIndexed
                    if (allowedLegacyTokens.any { line.contains(it) }) return@forEachIndexed
                    if (line.contains("JSONObject") || line.contains(".put(")) return@forEachIndexed

                    val match = kotlinKeyRegex.find(line) ?: kotlinBracketRegex.find(line)
                    if (match != null) {
                        val rel = file.relativeTo(repoRoot).path.replace('\\', '/')
                        violations += "$rel:${idx + 1} -> key '${match.groupValues[1]}' | $trimmed"
                    }
                }
            }

        jsFiles.filter { it.isFile }.forEach { file ->
            val lines = file.readLines()
            var contextCountdown = 0
            lines.forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                if (Regex("\\.(set|update)\\(\\s*\\{").containsMatchIn(line) &&
                    !line.contains("setCustomUserClaims") &&
                    !line.contains("sendEachForMulticast")
                ) {
                    contextCountdown = 22
                } else if (contextCountdown > 0) {
                    contextCountdown--
                    if (trimmed.startsWith("});") || trimmed.startsWith("}, { merge")) {
                        contextCountdown = 0
                    }
                }
                if (contextCountdown == 0) return@forEachIndexed
                if (allowedLegacyTokens.any { line.contains(it) }) return@forEachIndexed
                if (Regex("^\\s*details\\s*:").containsMatchIn(line)) {
                    contextCountdown = 0
                    return@forEachIndexed
                }
                val match = jsKeyRegex.find(line)
                if (match != null) {
                    val rel = file.relativeTo(repoRoot).path.replace('\\', '/')
                    violations += "$rel:${idx + 1} -> key '${match.groupValues[1]}' | $trimmed"
                }
            }
        }

        assertTrue(
            buildString {
                appendLine("[KHÔNG CHO PHÉP CHỈNH SỬA DB] Phát hiện code ghi dữ liệu sai chuẩn snake_case (camelCase):")
                violations.forEach { appendLine("  • $it") }
            },
            violations.isEmpty()
        )
    }

    private fun resolveRepoRoot(): File {
        var cur: File? = File(System.getProperty("user.dir")).canonicalFile
        while (cur != null) {
            if (File(cur, "settings.gradle.kts").exists() && File(cur, "firestore.rules").exists()) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Không tìm thấy thư mục gốc GrandSoniq chứa settings.gradle.kts")
    }
}
