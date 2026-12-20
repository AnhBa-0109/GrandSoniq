/**
 * Cập nhật đồng bộ tên Publisher (thay thế tên cũ/demo sang tên chính thức "GrandSoniq")
 * và chuẩn hóa tên người phát hành cho playlist biên tập / curated / album cũ chưa có publisher có tên.
 *
 * Chạy thử:
 *   node scripts/firebase/update_publisher_and_curated_names.js --dry-run
 *
 * Chạy cập nhật thật lên Firestore (`grandsoniq`):
 *   node scripts/firebase/update_publisher_and_curated_names.js
 */
const { admin, initFirestore } = require("./lib/helpers");

const APP_NAME = "GrandSoniq";
const DEFAULT_PUBLISHER_ID = "pub_grandsoniq";
const SYSTEM_OWNER_IDS = new Set([
  "",
  "system",
  "user_demo_01",
  "demo_admin_01",
  "demo_editor_free_01"
]);

const GOVERNANCE_USER_DISPLAY_NAMES = {
  demo_artist_premium_01: "GrandSoniq",
  demo_editor_free_01: "Biên tập viên GrandSoniq",
  demo_admin_01: "Quản trị viên GrandSoniq"
};

function isLegacyOrDemoName(value) {
  const clean = String(value || "").trim();
  return (
    !clean ||
    clean.toLowerCase() === "vsong" ||
    clean.toLowerCase() === "demo" ||
    /^demo\s+/i.test(clean)
  );
}

async function main() {
  const args = process.argv.slice(2);
  const isDryRun = args.includes("--dry-run");
  const keyArg = args.find((arg) => !arg.startsWith("--"));
  const db = initFirestore(__dirname, keyArg);
  const now = admin.firestore.FieldValue.serverTimestamp();
  const operations = [];

  // 1. Sửa tên trong collection `publishers` nếu đang là tên demo / tên cũ (VD: VSong)
  const pubSnap = await db.collection("publishers").get();
  const validPublisherNames = new Map();
  pubSnap.forEach((doc) => {
    const data = doc.data() || {};
    const currentName = String(data.name || "").trim();
    if (doc.id === DEFAULT_PUBLISHER_ID || isLegacyOrDemoName(currentName)) {
      validPublisherNames.set(doc.id, APP_NAME);
      if (currentName !== APP_NAME) {
        operations.push({
          ref: doc.ref,
          label: `publishers/${doc.id}: name "${currentName}" -> "${APP_NAME}"`,
          patch: { name: APP_NAME, updated_at: now }
        });
      }
    } else {
      validPublisherNames.set(doc.id, currentName);
    }
  });

  if (!pubSnap.docs.some((d) => d.id === DEFAULT_PUBLISHER_ID)) {
    validPublisherNames.set(DEFAULT_PUBLISHER_ID, APP_NAME);
    operations.push({
      ref: db.collection("publishers").doc(DEFAULT_PUBLISHER_ID),
      label: `publishers/${DEFAULT_PUBLISHER_ID}: tạo mới name="${APP_NAME}"`,
      patch: {
        id: DEFAULT_PUBLISHER_ID,
        name: APP_NAME,
        representative_uid: "demo_artist_premium_01",
        is_verified: true,
        status: "active",
        created_at: now,
        updated_at: now
      }
    });
  }

  // 2. Sửa `display_name` của các tài khoản đại diện publisher / editor / admin khỏi chữ "Demo ..."
  for (const [uid, cleanDisplayName] of Object.entries(GOVERNANCE_USER_DISPLAY_NAMES)) {
    const userRef = db.collection("users").doc(uid);
    const snap = await userRef.get();
    if (snap.exists) {
      const currentName = String((snap.data() || {}).display_name || "").trim();
      if (isLegacyOrDemoName(currentName) && currentName !== cleanDisplayName) {
        operations.push({
          ref: userRef,
          label: `users/${uid}: display_name "${currentName}" -> "${cleanDisplayName}"`,
          patch: { display_name: cleanDisplayName }
        });
      }
    }
    if (!isDryRun) {
      await admin.auth().updateUser(uid, { displayName: cleanDisplayName }).catch(() => {});
    }
  }

  // 3. Album chưa có publisher có tên -> gán `pub_grandsoniq` (GrandSoniq)
  const albumsSnap = await db.collection("albums").get();
  albumsSnap.forEach((doc) => {
    const data = doc.data() || {};
    const pubId = String(data.publisher_id || "").trim();
    const pubName = validPublisherNames.get(pubId) || "";
    if (!pubId || isLegacyOrDemoName(pubName)) {
      operations.push({
        ref: doc.ref,
        label: `albums/${doc.id} (${data.title || doc.id}): publisher_id "${pubId}" -> "${DEFAULT_PUBLISHER_ID}"`,
        patch: { publisher_id: DEFAULT_PUBLISHER_ID, updated_at: now }
      });
    }
  });

  // 4. Playlist hệ thống / editor / playlist cũ chưa có người phát hành có tên -> `owner_name = "GrandSoniq"`
  // (Không ghi đè các playlist cá nhân do người dùng thật tự tạo khi `owner_id` là user hợp lệ)
  const existingUserIds = new Set();
  const allUsersSnap = await db.collection("users").get();
  allUsersSnap.forEach((doc) => existingUserIds.add(doc.id));

  const playlistsSnap = await db.collection("playlists").get();
  playlistsSnap.forEach((doc) => {
    const data = doc.data() || {};
    const ownerId = String(data.owner_id || "").trim();
    const ownerName = String(data.owner_name || "").trim();
    const category = String(data.category || "").trim().toLowerCase();
    const isPublic = data.is_public !== false;

    const isEditorial = category === "editorial";
    const isCuratedOrAi = ["curated", "system", "ai", "ai_mix", "daily_mix", "auto_mix"].includes(category);
    const isSystemOwner = SYSTEM_OWNER_IDS.has(ownerId);
    const hasMissingOrDemoUserOwner = !ownerId || !existingUserIds.has(ownerId);
    const hasExplicitDemoOrLegacyOwnerName = Boolean(ownerName) && isLegacyOrDemoName(ownerName);

    if (
      isEditorial ||
      isCuratedOrAi ||
      (isPublic && isSystemOwner) ||
      hasMissingOrDemoUserOwner ||
      hasExplicitDemoOrLegacyOwnerName
    ) {
      if (ownerName !== APP_NAME || (!category && isSystemOwner && isPublic)) {
        const patch = {
          owner_name: APP_NAME,
          updated_at: now
        };
        if (!category && isSystemOwner && isPublic) {
          patch.category = "curated";
        }
        operations.push({
          ref: doc.ref,
          label: `playlists/${doc.id} (${data.name || doc.id}): owner_name "${ownerName}" -> "${APP_NAME}"`,
          patch
        });
      }
    }
  });

  console.log(`${isDryRun ? "[DRY-RUN] " : ""}Tổng số bản ghi cần cập nhật: ${operations.length}`);
  operations.forEach((op) => console.log(`  • ${op.label}`));

  if (isDryRun || operations.length === 0) {
    process.exit(0);
    return;
  }

  for (let i = 0; i < operations.length; i += 400) {
    const chunk = operations.slice(i, i + 400);
    const batch = db.batch();
    chunk.forEach((op) => batch.set(op.ref, op.patch, { merge: true }));
    await batch.commit();
  }
  console.log("✓ Đã cập nhật xong dữ liệu trên Firestore.");
  process.exit(0);
}

main().catch((err) => {
  console.error("Lỗi cập nhật Firestore:", err);
  process.exit(1);
});
