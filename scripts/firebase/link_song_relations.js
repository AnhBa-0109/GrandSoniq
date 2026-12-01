const fs = require("fs");
const path = require("path");
const admin = require("firebase-admin");

function findServiceAccountPath() {
  const searchDirs = [__dirname, path.resolve(__dirname, "../..")];
  for (const dir of searchDirs) {
    const explicit = path.join(dir, "serviceAccountKey.json");
    if (fs.existsSync(explicit)) return explicit;

    const files = fs.readdirSync(dir);
    const adminSdkFile = files.find(
      (f) => f.endsWith(".json") && f.includes("firebase-adminsdk")
    );
    if (adminSdkFile) return path.join(dir, adminSdkFile);
  }
  throw new Error(
    `Không tìm thấy serviceAccountKey.json trong ${__dirname}.`
  );
}

function splitCsv(raw) {
  return [...new Set(String(raw || "").split(",").map((s) => s.trim()).filter(Boolean))];
}

function printUsage() {
  console.log(`Cách dùng:
  1. Gán danh sách nhiều nghệ sĩ cho 1 bài hát:
     node link_song_relations.js set-artists <songId> <artistId1,artistId2,...>

  2. Thêm 1 (hoặc nhiều) nghệ sĩ kết hợp vào bài hát đang có:
     node link_song_relations.js add-artists <songId> <artistId1,artistId2,...>

  3. Gán 1 bài hát vào nhiều playlist (đồng bộ 2 chiều songs <-> playlists):
     node link_song_relations.js add-playlists <songId> <playlistId1,playlistId2,...>`);
}

async function resolveArtists(db, artistIds) {
  const names = [];
  for (const artistId of artistIds) {
    const snap = await db.collection("artists").doc(artistId).get();
    if (!snap.exists) {
      throw new Error(`Không tìm thấy nghệ sĩ artists/${artistId} trên Firestore.`);
    }
    const name = (snap.data()?.name || "").trim();
    if (!name) {
      throw new Error(`Nghệ sĩ artists/${artistId} chưa có trường name.`);
    }
    names.push(name);
  }
  return names;
}

async function run() {
  const [command, songId, idsCsv] = process.argv.slice(2);
  if (!command || !songId || !idsCsv) {
    printUsage();
    process.exit(1);
  }

  admin.initializeApp({
    credential: admin.credential.cert(findServiceAccountPath()),
  });
  const db = admin.firestore();

  const songRef = db.collection("songs").doc(songId);
  const songSnap = await songRef.get();
  if (!songSnap.exists) {
    throw new Error(`Không tìm thấy bài hát songs/${songId} trên Firestore.`);
  }
  const songData = songSnap.data() || {};
  const inputIds = splitCsv(idsCsv);
  if (inputIds.length === 0) {
    throw new Error("Danh sách ID truyền vào đang rỗng.");
  }

  if (command === "set-artists" || command === "add-artists") {
    const existingIds = Array.isArray(songData.artistIds)
      ? songData.artistIds.filter(Boolean)
      : songData.artistId
        ? [songData.artistId]
        : [];
    const targetIds =
      command === "add-artists"
        ? [...new Set([...existingIds, ...inputIds])]
        : inputIds;

    const targetNames = await resolveArtists(db, targetIds);
    const patch = {
      artistIds: targetIds,
      artistNames: targetNames,
      artistName: targetNames.join(", "),
    };
    if (Object.prototype.hasOwnProperty.call(songData, "artistId")) {
      patch.artistId = admin.firestore.FieldValue.delete();
    }
    await songRef.update(patch);
    console.log(`Đã cập nhật nghệ sĩ cho songs/${songId}:`, {
      artistIds: targetIds,
      artistNames: targetNames,
      artistName: patch.artistName,
    });
    process.exit(0);
  }

  if (command === "add-playlists") {
    const batch = db.batch();
    for (const plId of inputIds) {
      const plRef = db.collection("playlists").doc(plId);
      const plSnap = await plRef.get();
      if (!plSnap.exists) {
        throw new Error(`Không tìm thấy playlist playlists/${plId} trên Firestore.`);
      }
      batch.update(plRef, {
        songIds: admin.firestore.FieldValue.arrayUnion(songId),
      });
    }
    batch.update(songRef, {
      playlistIds: admin.firestore.FieldValue.arrayUnion(...inputIds),
    });
    await batch.commit();
    console.log(
      `Đã đồng bộ songs/${songId} vào các playlist: ${inputIds.join(", ")}`
    );
    process.exit(0);
  }

  printUsage();
  process.exit(1);
}

run().catch((err) => {
  console.error("Lỗi:", err.message || err);
  process.exit(1);
});
