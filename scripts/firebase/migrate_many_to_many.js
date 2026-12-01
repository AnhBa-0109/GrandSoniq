const fs = require("fs");
const path = require("path");
const admin = require("firebase-admin");

const isDryRun = process.argv.includes("--dry-run");
const customKeyArg = process.argv.slice(2).find((arg) => arg !== "--dry-run");

function findServiceAccountPath() {
  if (customKeyArg) {
    const resolved = path.resolve(customKeyArg);
    if (!fs.existsSync(resolved)) {
      throw new Error(`Không tìm thấy file key tại: ${resolved}`);
    }
    return resolved;
  }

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
    "Chưa tìm thấy file Service Account JSON.\n" +
      `Hãy đặt serviceAccountKey.json vào ${__dirname}, hoặc chạy: node migrate_many_to_many.js "<đường_dẫn_file.json>"`
  );
}

function uniqueStrings(values) {
  return [...new Set(values.filter((v) => typeof v === "string" && v.trim().length > 0).map((v) => v.trim()))];
}

function sameStringArray(a, b) {
  return Array.isArray(a) && a.length === b.length && a.every((v, i) => v === b[i]);
}

function formatPatchForLog(patch, deleteSentinel) {
  const printable = {};
  for (const [key, value] of Object.entries(patch)) {
    printable[key] = value === deleteSentinel ? "<DELETE>" : value;
  }
  return JSON.stringify(printable);
}

async function commitUpdates(db, updates) {
  const BATCH_LIMIT = 400;
  for (let i = 0; i < updates.length; i += BATCH_LIMIT) {
    const chunk = updates.slice(i, i + BATCH_LIMIT);
    const batch = db.batch();
    for (const { ref, data } of chunk) {
      batch.update(ref, data);
    }
    await batch.commit();
  }
}

async function migrate() {
  const keyPath = findServiceAccountPath();
  const serviceAccount = JSON.parse(fs.readFileSync(keyPath, "utf8"));
  if (serviceAccount.type !== "service_account") {
    throw new Error(`File ${keyPath} không phải Service Account Key.`);
  }

  admin.initializeApp({
    credential: admin.credential.cert(serviceAccount),
  });

  const db = admin.firestore();
  const deleteField = admin.firestore.FieldValue.delete();
  const [artistsSnap, playlistsSnap, songsSnap] = await Promise.all([
    db.collection("artists").get(),
    db.collection("playlists").get(),
    db.collection("songs").get(),
  ]);

  const artistNameById = new Map();
  for (const doc of artistsSnap.docs) {
    const data = doc.data() || {};
    if (typeof data.name === "string" && data.name.trim()) {
      artistNameById.set(doc.id, data.name.trim());
    }
  }

  // Ánh xạ songId -> Set<playlistId> từ playlists[].songIds
  const playlistsBySongId = new Map();
  const songsByPlaylistId = new Map();
  for (const doc of playlistsSnap.docs) {
    const data = doc.data() || {};
    const songIds = uniqueStrings(Array.isArray(data.songIds) ? data.songIds : []);
    songsByPlaylistId.set(doc.id, songIds);
    for (const songId of songIds) {
      if (!playlistsBySongId.has(songId)) {
        playlistsBySongId.set(songId, new Set());
      }
      playlistsBySongId.get(songId).add(doc.id);
    }
  }

  const updates = [];

  for (const doc of songsSnap.docs) {
    const data = doc.data() || {};
    const currentArtistId = typeof data.artistId === "string" ? data.artistId.trim() : "";
    const currentArtistName = typeof data.artistName === "string" ? data.artistName.trim() : "";

    const mergedArtistIds = uniqueStrings([
      ...(Array.isArray(data.artistIds) ? data.artistIds : []),
      currentArtistId,
    ]);

    const singleArtistDbName =
      mergedArtistIds.length === 1 ? artistNameById.get(mergedArtistIds[0]) || "" : "";
    const splitLegacyNames =
      currentArtistName && singleArtistDbName === currentArtistName
        ? [currentArtistName]
        : currentArtistName
          ? currentArtistName.split(",").map((s) => s.trim())
          : [];
    const lookupNames = mergedArtistIds.map((id) => artistNameById.get(id) || "");
    const existingArtistNames = uniqueStrings(
      Array.isArray(data.artistNames) ? data.artistNames : []
    );
    const mergedArtistNames =
      existingArtistNames.length > 0
        ? existingArtistNames
        : uniqueStrings(splitLegacyNames.length > 0 ? splitLegacyNames : lookupNames);

    const existingPlaylistIds = uniqueStrings(
      Array.isArray(data.playlistIds) ? data.playlistIds : []
    );
    const fromPlaylists = [...(playlistsBySongId.get(doc.id) || [])];
    const mergedPlaylistIds = uniqueStrings([...existingPlaylistIds, ...fromPlaylists]);

    // Đồng bộ ngược lại nếu song.playlistIds có playlistId mà playlist.songIds chưa có song.id
    for (const plId of mergedPlaylistIds) {
      if (songsByPlaylistId.has(plId)) {
        const list = songsByPlaylistId.get(plId);
        if (!list.includes(doc.id)) {
          list.push(doc.id);
        }
      }
    }

    const patch = {};
    if (!sameStringArray(data.artistIds, mergedArtistIds)) {
      patch.artistIds = mergedArtistIds;
    }
    if (!sameStringArray(data.artistNames, mergedArtistNames)) {
      patch.artistNames = mergedArtistNames;
    }
    if (Object.prototype.hasOwnProperty.call(data, "artistId")) {
      patch.artistId = deleteField;
    }
    const formattedArtistNames = mergedArtistNames.join(", ");
    if (formattedArtistNames && currentArtistName !== formattedArtistNames) {
      patch.artistName = formattedArtistNames;
    }
    if (!sameStringArray(data.playlistIds, mergedPlaylistIds)) {
      patch.playlistIds = mergedPlaylistIds;
    }

    if (Object.keys(patch).length > 0) {
      updates.push({ ref: doc.ref, id: doc.id, collection: "songs", data: patch });
    }
  }

  for (const doc of playlistsSnap.docs) {
    const data = doc.data() || {};
    const existingSongIds = Array.isArray(data.songIds) ? data.songIds : [];
    const targetSongIds = songsByPlaylistId.get(doc.id) || [];
    if (!sameStringArray(existingSongIds, targetSongIds)) {
      updates.push({
        ref: doc.ref,
        id: doc.id,
        collection: "playlists",
        data: { songIds: targetSongIds },
      });
    }
  }

  if (updates.length === 0) {
    console.log("Firestore đã chuẩn hóa quan hệ nhiều-nhiều, không có document nào cần cập nhật.");
    process.exit(0);
  }

  console.log(
    `${isDryRun ? "[DRY-RUN] " : ""}Phát hiện ${updates.length} document cần cập nhật:`
  );
  for (const item of updates) {
    console.log(` - ${item.collection}/${item.id}: ${formatPatchForLog(item.data, deleteField)}`);
  }

  if (!isDryRun) {
    await commitUpdates(db, updates);
    console.log(`Đã cập nhật thành công ${updates.length} document trên Firestore.`);
  }

  process.exit(0);
}

migrate().catch((err) => {
  console.error("Lỗi khi migrate Firestore:", err.message || err);
  process.exit(1);
});
