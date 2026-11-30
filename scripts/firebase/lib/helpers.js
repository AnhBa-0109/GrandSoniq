const fs = require("fs");
const path = require("path");
const admin = require("firebase-admin");

const KNOWN_GENRES = {
  vpop: { id: "vpop", name: "V-Pop" },
  nhactre: { id: "vpop", name: "V-Pop" },
  pop: { id: "vpop", name: "V-Pop" },
  ballad: { id: "ballad", name: "Ballad" },
  indie: { id: "indie", name: "Indie" },
  chill: { id: "chill", name: "Chill" },
  lofi: { id: "chill", name: "Chill" },
  acoustic: { id: "acoustic", name: "Acoustic" },
  rap: { id: "rap", name: "Rap / Hip-Hop" },
  hiphop: { id: "rap", name: "Rap / Hip-Hop" }
};

function stripVietnamese(input) {
  if (!input) return "";
  return String(input)
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D");
}

function slugify(input) {
  return stripVietnamese(input)
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "");
}

function normalizeGenre(rawGenre) {
  const trimmed = String(rawGenre || "").trim();
  if (!trimmed) return { id: "vpop", name: "V-Pop" };
  const key = slugify(trimmed).replace(/_/g, "");
  if (KNOWN_GENRES[key]) return { ...KNOWN_GENRES[key] };
  return {
    id: slugify(trimmed) || "vpop",
    name: trimmed
  };
}

function parseSongFilename(basename) {
  const clean = String(basename || "").trim();
  const parts = clean
    .split(" - ")
    .map((p) => p.trim())
    .filter(Boolean);
  if (parts.length >= 2) {
    return {
      title: parts[0],
      artistName: parts.slice(1).join(" - ")
    };
  }
  return {
    title: clean || "Bài hát chưa đặt tên",
    artistName: "Nghệ sĩ"
  };
}

function parseSidecarAssetName(basename) {
  const clean = String(basename || "").trim();
  const lower = clean.toLowerCase();

  if (lower.startsWith("album - ")) {
    const rest = clean.slice("album - ".length).split(" - ").map((s) => s.trim()).filter(Boolean);
    if (rest.length >= 2) {
      return { type: "album", albumTitle: rest[0], artistName: rest.slice(1).join(" - ") };
    }
    if (rest.length === 1) {
      return { type: "album", albumTitle: rest[0], artistName: "" };
    }
  }

  if (lower.startsWith("artist - ")) {
    const rest = clean.slice("artist - ".length).split(" - ").map((s) => s.trim()).filter(Boolean);
    if (rest.length >= 2) {
      const kind = rest[rest.length - 1].toLowerCase();
      const artistName = rest.slice(0, -1).join(" - ");
      if (kind === "avatar") return { type: "artist_avatar", artistName };
      if (kind === "cover" || kind === "banner") return { type: "artist_cover", artistName };
    }
    if (rest.length === 1) {
      return { type: "artist_avatar", artistName: rest[0] };
    }
  }

  if (lower.startsWith("playlist - ")) {
    const playlistName = clean.slice("playlist - ".length).trim();
    if (playlistName) {
      return { type: "playlist", playlistName };
    }
  }

  return null;
}

function resolveLyricsContent(entry, baseDir) {
  if (entry.lyricsFile) {
    const filePath = path.resolve(baseDir, entry.lyricsFile);
    if (fs.existsSync(filePath)) {
      return fs.readFileSync(filePath, "utf8").replace(/\r\n/g, "\n").trim();
    }
  }
  if (entry.id) {
    const conventionPath = path.resolve(baseDir, "lyrics", `${entry.id}.lrc`);
    if (fs.existsSync(conventionPath)) {
      return fs.readFileSync(conventionPath, "utf8").replace(/\r\n/g, "\n").trim();
    }
  }
  return String(entry.lyrics || "").replace(/\r\n/g, "\n").trim();
}

function toTimestamp(value, fallbackMs = Date.now()) {
  if (value instanceof admin.firestore.Timestamp) return value;
  if (typeof value === "number" && Number.isFinite(value)) {
    return admin.firestore.Timestamp.fromMillis(value);
  }
  if (typeof value === "string" && value.trim()) {
    const parsed = Date.parse(value);
    if (!Number.isNaN(parsed)) {
      return admin.firestore.Timestamp.fromMillis(parsed);
    }
  }
  return admin.firestore.Timestamp.fromMillis(fallbackMs);
}

function buildGenreDoc(raw) {
  const genre = normalizeGenre(raw.name || raw.id);
  const id = raw.id || genre.id;
  return {
    id,
    data: {
      name: raw.name || genre.name
    }
  };
}

function buildArtistDoc(raw) {
  const name = String(raw.name || "Nghệ sĩ").trim();
  const id = raw.id || `art_${slugify(name)}`;
  return {
    id,
    data: {
      id,
      name,
      nameLowercase: String(raw.nameLowercase || name).toLowerCase(),
      avatarUrl: raw.avatarUrl || "",
      coverUrl: raw.coverUrl || raw.avatarUrl || "",
      bio: raw.bio || `Hồ sơ nghệ sĩ ${name}.`,
      followerCount: typeof raw.followerCount === "number" ? raw.followerCount : 1000,
      isVerified: raw.isVerified !== undefined ? Boolean(raw.isVerified) : true
    }
  };
}

function buildAlbumDoc(raw, fallbackMs = Date.now()) {
  const title = String(raw.title || "Single").trim();
  const artistName = String(raw.artistName || "").trim();
  const artistId = raw.artistId || (artistName ? `art_${slugify(artistName)}` : "");
  const id = raw.id || `alb_${slugify(title)}${artistName ? `_${slugify(artistName)}` : ""}`;
  return {
    id,
    data: {
      id,
      title,
      titleLowercase: String(raw.titleLowercase || title).toLowerCase(),
      artistId,
      artistName,
      coverUrl: raw.coverUrl || "",
      songIds: Array.isArray(raw.songIds) ? raw.songIds : [],
      releaseDate: toTimestamp(raw.releaseDate, fallbackMs)
    }
  };
}

function buildSongDoc(raw, baseDir, fallbackMs = Date.now()) {
  const title = String(raw.title || "Bài hát").trim();
  const artistName = String(raw.artistName || "Nghệ sĩ").trim();
  const artistId = raw.artistId || `art_${slugify(artistName)}`;
  const id = raw.id || `song_${slugify(title)}_${slugify(artistName)}`;
  const genreInfo = normalizeGenre(raw.genre || raw.genreId || "V-Pop");
  const audioUrl = String(raw.audioUrl || "").trim();
  const rawAudioUrls = raw.audioUrls || {};
  const lyrics = resolveLyricsContent({ ...raw, id }, baseDir);

  return {
    id,
    data: {
      id,
      title,
      titleLowercase: String(raw.titleLowercase || title).toLowerCase(),
      artistId,
      artistName,
      albumId: raw.albumId || "",
      genre: raw.genre || genreInfo.name,
      genreId: raw.genreId || genreInfo.id,
      mood: raw.mood || "Chill",
      audioUrl,
      audioUrls: {
        normal: String(rawAudioUrls.normal || audioUrl),
        high: String(rawAudioUrls.high || audioUrl),
        lossless: String(rawAudioUrls.lossless || "")
      },
      coverUrl: raw.coverUrl || "",
      mvUrl: raw.mvUrl || "",
      shortVideoUrl: raw.shortVideoUrl || "",
      duration: typeof raw.duration === "number" ? Math.round(raw.duration) : 0,
      playCount: typeof raw.playCount === "number" ? raw.playCount : 0,
      lyrics,
      isPremium: Boolean(raw.isPremium),
      createdAt: toTimestamp(raw.createdAt, fallbackMs)
    }
  };
}

function buildPlaylistDoc(raw, fallbackMs = Date.now()) {
  const name = String(raw.name || "Playlist mới").trim();
  const id = raw.id || `pl_${slugify(name)}`;
  return {
    id,
    data: {
      id,
      name,
      description: raw.description || `Tuyển chọn ${name}.`,
      ownerId: raw.ownerId || "system",
      ownerName: raw.ownerName || "GrandSoniq",
      coverUrl: raw.coverUrl || "",
      category: raw.category || "mood",
      songIds: Array.isArray(raw.songIds) ? raw.songIds : [],
      isPublic: raw.isPublic !== undefined ? Boolean(raw.isPublic) : true,
      isCollaborative: Boolean(raw.isCollaborative),
      collaboratorIds: Array.isArray(raw.collaboratorIds) ? raw.collaboratorIds : [],
      createdAt: toTimestamp(raw.createdAt, fallbackMs)
    }
  };
}

function buildUserDoc(raw, fallbackMs = Date.now()) {
  const uid = raw.uid || "user_demo_01";
  const settings = raw.settings || {};
  return {
    id: uid,
    data: {
      uid,
      displayName: raw.displayName || "Nguyễn Văn A",
      email: raw.email || "demo@grandsoniq.app",
      avatarUrl: raw.avatarUrl || "",
      favoriteSongIds: Array.isArray(raw.favoriteSongIds) ? raw.favoriteSongIds : [],
      recentSongIds: Array.isArray(raw.recentSongIds) ? raw.recentSongIds : [],
      followingArtistIds: Array.isArray(raw.followingArtistIds) ? raw.followingArtistIds : [],
      followingUserIds: Array.isArray(raw.followingUserIds) ? raw.followingUserIds : [],
      savedAlbumIds: Array.isArray(raw.savedAlbumIds) ? raw.savedAlbumIds : [],
      isPremium: Boolean(raw.isPremium),
      premiumUntil: raw.premiumUntil || null,
      settings: {
        audioQuality: settings.audioQuality || "high",
        wifiOnlyDownload: settings.wifiOnlyDownload !== undefined ? Boolean(settings.wifiOnlyDownload) : true,
        dataSaver: Boolean(settings.dataSaver)
      },
      createdAt: toTimestamp(raw.createdAt, fallbackMs)
    }
  };
}

function findServiceAccountPath(baseDir, explicitArg) {
  if (explicitArg) {
    const resolved = path.resolve(explicitArg);
    if (!fs.existsSync(resolved)) {
      throw new Error(`Không tìm thấy file key tại: ${resolved}`);
    }
    return resolved;
  }

  const searchDirs = [baseDir, path.resolve(baseDir, "../..")];
  for (const dir of searchDirs) {
    const explicit = path.join(dir, "serviceAccountKey.json");
    if (fs.existsSync(explicit)) return explicit;

    if (fs.existsSync(dir)) {
      const files = fs.readdirSync(dir);
      const adminSdkFile = files.find(
        (f) => f.endsWith(".json") && f.includes("firebase-adminsdk")
      );
      if (adminSdkFile) return path.join(dir, adminSdkFile);
    }
  }

  throw new Error(
    "Chưa tìm thấy file Service Account JSON.\n" +
      "Hãy copy file *firebase-adminsdk*.json (hoặc đổi tên thành serviceAccountKey.json) " +
      `vào thư mục ${baseDir}, hoặc truyền đường dẫn file key làm tham số.`
  );
}

function initFirestore(baseDir, explicitArg) {
  const keyPath = findServiceAccountPath(baseDir, explicitArg);
  const serviceAccount = JSON.parse(fs.readFileSync(keyPath, "utf8"));
  if (serviceAccount.type !== "service_account") {
    throw new Error(
      `File ${keyPath} không phải Service Account Key (type != "service_account").`
    );
  }
  if (!admin.apps.length) {
    admin.initializeApp({
      credential: admin.credential.cert(serviceAccount)
    });
  }
  return admin.firestore();
}

module.exports = {
  admin,
  stripVietnamese,
  slugify,
  normalizeGenre,
  parseSongFilename,
  parseSidecarAssetName,
  resolveLyricsContent,
  buildGenreDoc,
  buildArtistDoc,
  buildAlbumDoc,
  buildSongDoc,
  buildPlaylistDoc,
  buildUserDoc,
  findServiceAccountPath,
  initFirestore
};
