/**
 * Kiểm tra tĩnh mã nguồn để ngăn chặn việc code ghi dữ liệu lên Firestore sai chuẩn `snake_case`.
 * Nếu phát hiện bất kỳ key `camelCase` nào trong lệnh ghi Firestore, script trả về mã lỗi 1
 * kèm thông báo không cho phép chỉnh sửa DB làm lệch định dạng.
 *
 * Chạy: node scripts/firebase/check_snake_case_code.js
 */
const fs = require("node:fs");
const path = require("node:path");

const ROOT_DIR = path.resolve(__dirname, "../..");

const KOTLIN_DIR = path.join(ROOT_DIR, "app/src/main");
const FUNCTIONS_FILES = [
  path.join(ROOT_DIR, "functions/index.js"),
  path.join(ROOT_DIR, "functions/notifications.js")
];
const SEED_FILES = [
  path.join(ROOT_DIR, "scripts/firebase/seed_roles_demo.js")
];

// Một số field legacy đặc thù ở subcollection `weeklyDna` (chưa migrate subcollection) hoặc key xóa dọn `FieldValue.delete()`
const ALLOWED_LEGACY_LINES = [
  "FieldValue.delete()",
  "weeklyDna",
  "weekKey",
  "totalValidPlays",
  "totalListeningMs",
  "artistCounts.",
  "genreCounts.",
  "hourCounts."
];

function walkKotlin(dir, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === "build" || entry.name === ".gradle") continue;
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walkKotlin(full, out);
    else if (full.endsWith(".kt")) out.push(full);
  }
  return out;
}

function isAllowedLegacyLine(line) {
  return ALLOWED_LEGACY_LINES.some((token) => line.includes(token));
}

function scanKotlinFile(filePath) {
  const content = fs.readFileSync(filePath, "utf8");
  if (!content.includes(".collection(")) return [];
  const lines = content.split(/\r?\n/);
  const violations = [];

  // Theo dõi ngữ cảnh map ghi Firestore (`mapOf(`, `mutableMapOf(`, `.update(`, `.set(`) nhưng bỏ qua JSONObject / SQLite / SharedPrefs
  let inFirestoreWriteContext = 0;
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const trimmed = line.trim();
    if (trimmed.startsWith("//") || trimmed.startsWith("*")) continue;

    if (
      /(\.(set|update)\(|collection\([^)]+\)\.document\([^)]*\)\.(set|update)\()/.test(line) &&
      !line.includes("JSONObject")
    ) {
      inFirestoreWriteContext = 18;
    } else if (inFirestoreWriteContext > 0) {
      inFirestoreWriteContext--;
    }

    if (inFirestoreWriteContext === 0) continue;
    if (isAllowedLegacyLine(line)) continue;
    if (line.includes("JSONObject") || line.includes(".put(")) continue;

    const match = line.match(/"([a-z][a-zA-Z0-9]*[A-Z][a-zA-Z0-9]*)"\s+to\b/);
    if (match) {
      violations.push({
        file: path.relative(ROOT_DIR, filePath),
        line: i + 1,
        key: match[1],
        snippet: trimmed
      });
    }
    const bracketAssign = line.match(/\[\s*"([a-z][a-zA-Z0-9]*[A-Z][a-zA-Z0-9]*)"\s*\]\s*=/);
    if (bracketAssign) {
      violations.push({
        file: path.relative(ROOT_DIR, filePath),
        line: i + 1,
        key: bracketAssign[1],
        snippet: trimmed
      });
    }
  }
  return violations;
}

function scanJsFile(filePath) {
  if (!fs.existsSync(filePath)) return [];
  const content = fs.readFileSync(filePath, "utf8");
  const lines = content.split(/\r?\n/);
  const violations = [];
  let inDbWrite = 0;

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const trimmed = line.trim();
    if (trimmed.startsWith("//") || trimmed.startsWith("*")) continue;

    if (/\.(set|update)\(\s*\{/.test(line) && !line.includes("setCustomUserClaims") && !line.includes("sendEachForMulticast")) {
      inDbWrite = 22;
    } else if (inDbWrite > 0) {
      inDbWrite--;
      if (trimmed.startsWith("});") || trimmed.startsWith("}, { merge")) {
        inDbWrite = 0;
      }
    }

    if (inDbWrite === 0) continue;
    if (isAllowedLegacyLine(line)) continue;
    if (/^\s*details\s*:/.test(line)) {
      inDbWrite = 0;
      continue;
    }

    const match = line.match(/^\s*([a-z][a-zA-Z0-9]*[A-Z][a-zA-Z0-9]*)\s*:/);
    if (match) {
      violations.push({
        file: path.relative(ROOT_DIR, filePath),
        line: i + 1,
        key: match[1],
        snippet: trimmed
      });
    }
  }
  return violations;
}

function main() {
  const kotlinFiles = walkKotlin(KOTLIN_DIR);
  const violations = [
    ...kotlinFiles.flatMap(scanKotlinFile),
    ...FUNCTIONS_FILES.flatMap(scanJsFile),
    ...SEED_FILES.flatMap(scanJsFile)
  ];

  if (violations.length > 0) {
    console.error("======================================================================");
    console.error("[KHÔNG CHO PHÉP CHỈNH SỬA DB] Phát hiện code ghi dữ liệu sai chuẩn snake_case!");
    console.error("Hệ thống GrandSoniq bắt buộc toàn bộ field trên Firestore phải là snake_case.");
    console.error("Các vị trí vi phạm làm lệch định dạng sang camelCase:");
    for (const v of violations) {
      console.error(`  • ${v.file}:${v.line} -> key "${v.key}" | ${v.snippet}`);
    }
    console.error("======================================================================");
    process.exit(1);
  }

  console.log(
    `[OK] Đã kiểm tra ${kotlinFiles.length} file Kotlin và ${FUNCTIONS_FILES.length + SEED_FILES.length} file JS: không có code nào ghi camelCase lên Firestore.`
  );
}

main();
