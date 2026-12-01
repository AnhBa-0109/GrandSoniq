const fs = require("fs");
const path = require("path");
const {
  admin,
  syncPlaylistLinksInCatalog,
  buildGenreDoc,
  buildArtistDoc,
  buildAlbumDoc,
  buildSongDoc,
  buildPlaylistDoc,
  buildUserDoc,
  initFirestore
} = require("./lib/helpers");

const BASE_DIR = __dirname;
const DATA_PATH = path.join(BASE_DIR, "data.json");
const BATCH_LIMIT = 400;

async function commitOperations(db, operations, isDryRun) {
  if (isDryRun) {
    console.log(`[DRY-RUN] Tổng cộng ${operations.length} document sẽ được ghi lên Firestore:`);
    const counts = operations.reduce((acc, op) => {
      acc[op.collection] = (acc[op.collection] || 0) + 1;
      return acc;
    }, {});
    Object.entries(counts).forEach(([col, count]) => {
      console.log(`  • ${col}: ${count} doc`);
    });
    return;
  }

  for (let i = 0; i < operations.length; i += BATCH_LIMIT) {
    const chunk = operations.slice(i, i + BATCH_LIMIT);
    const batch = db.batch();
    for (const op of chunk) {
      const ref = db.collection(op.collection).doc(op.id);
      batch.set(ref, op.data, { merge: true });
    }
    await batch.commit();
  }
}

async function seed() {
  const args = process.argv.slice(2);
  const isDryRun = args.includes("--dry-run");
  const keyArg = args.find((arg) => !arg.startsWith("--"));

  if (!fs.existsSync(DATA_PATH)) {
    throw new Error(`Không tìm thấy file dữ liệu: ${DATA_PATH}`);
  }

  const rawData = JSON.parse(fs.readFileSync(DATA_PATH, "utf8"));
  const baseMs = Date.now();
  const operations = [];
  const syncedCatalog = syncPlaylistLinksInCatalog(rawData.songs || [], rawData.playlists || []);

  (rawData.genres || []).forEach((item) => {
    const doc = buildGenreDoc(item);
    operations.push({ collection: "genres", id: doc.id, data: doc.data });
  });

  (rawData.artists || []).forEach((item) => {
    const doc = buildArtistDoc(item);
    operations.push({ collection: "artists", id: doc.id, data: doc.data });
  });

  (rawData.albums || []).forEach((item, index) => {
    const doc = buildAlbumDoc(item, baseMs - index * 60_000);
    operations.push({ collection: "albums", id: doc.id, data: doc.data });
  });

  syncedCatalog.songs.forEach((item, index) => {
    const doc = buildSongDoc(item, BASE_DIR, baseMs - index * 60_000);
    const data = isDryRun
      ? doc.data
      : { ...doc.data, artistId: admin.firestore.FieldValue.delete() };
    operations.push({ collection: "songs", id: doc.id, data });
  });

  syncedCatalog.playlists.forEach((item, index) => {
    const doc = buildPlaylistDoc(item, baseMs - index * 60_000);
    operations.push({ collection: "playlists", id: doc.id, data: doc.data });
  });

  if (rawData.demoUser) {
    const userDoc = buildUserDoc(rawData.demoUser, baseMs);
    operations.push({ collection: "users", id: userDoc.id, data: userDoc.data });
  }

  const primarySongId = rawData.songs?.[0]?.id || "";
  const primaryUserId = rawData.demoUser?.uid || "user_demo_01";
  const nowTs = admin.firestore.Timestamp.fromMillis(baseMs);
  const oneMonthLaterTs = admin.firestore.Timestamp.fromMillis(
    baseMs + 30 * 24 * 60 * 60 * 1000
  );

  if (primarySongId) {
    operations.push({
      collection: "comments",
      id: "cmt_001",
      data: {
        id: "cmt_001",
        targetId: primarySongId,
        targetType: "song",
        userId: primaryUserId,
        userName: rawData.demoUser?.displayName || "Nguyễn Văn A",
        userAvatar: "",
        content: "Bình luận theo nhịp nhạc.",
        songPositionMs: 15000,
        createdAt: nowTs
      }
    });

    operations.push({
      collection: "listeningRooms",
      id: "JAM889",
      data: {
        id: "JAM889",
        hostId: primaryUserId,
        roomName: "Phòng nhạc cuối tuần",
        isActive: true,
        memberIds: [primaryUserId],
        currentSongId: primarySongId,
        isPlaying: false,
        positionMs: 0,
        queueSongIds: [primarySongId],
        updatedAt: nowTs
      }
    });
  }

  if (rawData.demoUser) {
    operations.push({
      collection: "subscriptions",
      id: "sub_001",
      data: {
        id: "sub_001",
        userId: primaryUserId,
        planType: "monthly",
        amount: 59000,
        currency: "VND",
        provider: "google_play",
        status: "active",
        startDate: nowTs,
        endDate: oneMonthLaterTs
      }
    });
  }

  const db = isDryRun ? null : initFirestore(BASE_DIR, keyArg);
  await commitOperations(db, operations, isDryRun);

  if (!isDryRun) {
    console.log(`Đã đồng bộ thành công ${operations.length} document lên Firestore.`);
  }
}

seed().catch((err) => {
  console.error("Lỗi khi seed Firestore:", err.message || err);
  process.exit(1);
});
