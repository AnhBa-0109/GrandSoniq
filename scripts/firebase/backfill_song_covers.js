/**
 * Đồng bộ ảnh nền (`cover_url`) cho các bài hát có nghệ sĩ tham gia (`song_artists`, `artist_ids`, `artist_id`)
 * nhưng chưa có `cover_url`, bằng cách lấy `avatar_url` / `cover_url` của nghệ sĩ tham gia (ưu tiên Main Artist).
 * Đồng thời cập nhật lại ảnh bìa cho các playlist/album đang trống `cover_url` nếu bài hát bên trong vừa được bổ sung ảnh.
 *
 * Chạy thử:
 *   node scripts/firebase/backfill_song_covers.js --dry-run
 *
 * Chạy cập nhật thật lên Firestore:
 *   node scripts/firebase/backfill_song_covers.js
 */
const { admin, initFirestore } = require("./lib/helpers");

function pickArtistImage(artistData = {}) {
  return String(
    artistData.avatar_url ||
    artistData.cover_url ||
    artistData.image_url ||
    artistData.avatarUrl ||
    artistData.coverUrl ||
    ""
  ).trim();
}

function rolePriority(rawRole) {
  const role = String(rawRole || "").trim().toLowerCase();
  if (role === "main" || role === "primary") return 0;
  if (role === "featured") return 1;
  if (role === "composer" || role === "writer" || role === "songwriter") return 2;
  if (role === "producer") return 3;
  return 4;
}

async function main() {
  const args = process.argv.slice(2);
  const isDryRun = args.includes("--dry-run");
  const keyArg = args.find((arg) => !arg.startsWith("--"));
  const db = initFirestore(__dirname, keyArg);
  const now = admin.firestore.FieldValue.serverTimestamp();

  const [songsSnap, artistsSnap, songArtistsSnap, albumsSnap, playlistsSnap] = await Promise.all([
    db.collection("songs").get(),
    db.collection("artists").get(),
    db.collection("song_artists").get(),
    db.collection("albums").get(),
    db.collection("playlists").get()
  ]);

  const artistMap = new Map();
  artistsSnap.forEach((doc) => artistMap.set(doc.id, doc.data() || {}));

  const linksBySong = new Map();
  songArtistsSnap.forEach((doc) => {
    const data = doc.data() || {};
    const songId = String(data.song_id || "").trim();
    const artistId = String(data.artist_id || "").trim();
    if (!songId || !artistId) return;
    if (!linksBySong.has(songId)) linksBySong.set(songId, []);
    linksBySong.get(songId).push({
      artistId,
      priority: rolePriority(data.role || data.artist_role),
      position: Number(data.position || data.display_order || 9999)
    });
  });

  const operations = [];
  const songCoverById = new Map();

  songsSnap.forEach((doc) => {
    const data = doc.data() || {};
    const currentCover = String(data.cover_url || data.coverUrl || "").trim();
    if (currentCover) {
      songCoverById.set(doc.id, currentCover);
      return;
    }

    const orderedLinks = [...(linksBySong.get(doc.id) || [])]
      .sort((a, b) => (a.priority - b.priority) || (a.position - b.position))
      .map((l) => l.artistId);

    const candidateArtistIds = [
      ...new Set([
        ...orderedLinks,
        ...(Array.isArray(data.artist_ids) ? data.artist_ids : []),
        ...(Array.isArray(data.artistIds) ? data.artistIds : []),
        String(data.artist_id || data.artistId || "")
      ].map((id) => String(id || "").trim()).filter(Boolean))
    ];

    const fallbackCover = candidateArtistIds
      .map((aid) => pickArtistImage(artistMap.get(aid)))
      .find(Boolean) || "";

    if (fallbackCover) {
      songCoverById.set(doc.id, fallbackCover);
      operations.push({
        ref: doc.ref,
        label: `songs/${doc.id} ("${String(data.title || doc.id)}"): cover_url -> ${fallbackCover}`,
        patch: {
          cover_url: fallbackCover,
          updated_at: now
        }
      });
    }
  });

  albumsSnap.forEach((doc) => {
    const data = doc.data() || {};
    const currentCover = String(data.cover_url || data.coverUrl || "").trim();
    if (currentCover) return;
    const songIds = Array.isArray(data.song_ids) ? data.song_ids : [];
    let resolvedCover = songIds.map((sid) => songCoverById.get(String(sid || "").trim())).find(Boolean) || "";
    if (!resolvedCover) {
      const aid = String(data.artist_id || data.artistId || "").trim();
      if (aid) resolvedCover = pickArtistImage(artistMap.get(aid));
    }
    if (resolvedCover) {
      operations.push({
        ref: doc.ref,
        label: `albums/${doc.id} ("${String(data.title || doc.id)}"): cover_url -> ${resolvedCover}`,
        patch: {
          cover_url: resolvedCover,
          updated_at: now
        }
      });
    }
  });

  playlistsSnap.forEach((doc) => {
    const data = doc.data() || {};
    const currentCover = String(data.cover_url || data.coverUrl || "").trim();
    if (currentCover) return;
    const songIds = Array.isArray(data.song_ids) ? data.song_ids : [];
    const resolvedCover = songIds.map((sid) => songCoverById.get(String(sid || "").trim())).find(Boolean) || "";
    if (resolvedCover) {
      operations.push({
        ref: doc.ref,
        label: `playlists/${doc.id} ("${String(data.name || doc.id)}"): cover_url -> ${resolvedCover}`,
        patch: {
          cover_url: resolvedCover,
          updated_at: now
        }
      });
    }
  });

  console.log(`Found ${operations.length} document(s) to update${isDryRun ? " [DRY RUN]" : ""}.`);
  operations.forEach((op) => console.log(" -", op.label));

  if (!isDryRun && operations.length > 0) {
    for (let i = 0; i < operations.length; i += 400) {
      const chunk = operations.slice(i, i + 400);
      const batch = db.batch();
      chunk.forEach((op) => batch.update(op.ref, op.patch));
      await batch.commit();
    }
    console.log(`Updated ${operations.length} document(s) in Firestore.`);
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
