const fs = require("fs");
const path = require("path");
const dotenv = require("dotenv");
const { v2: cloudinary } = require("cloudinary");
const {
  admin,
  slugify,
  normalizeGenre,
  parseSongFilename,
  parseSidecarAssetName,
  buildGenreDoc,
  buildArtistDoc,
  buildAlbumDoc,
  buildSongDoc,
  buildPlaylistDoc,
  initFirestore
} = require("./lib/helpers");

const BASE_DIR = __dirname;
const INBOX_DIR = path.join(BASE_DIR, "inbox");
const UPLOADED_DIR = path.join(BASE_DIR, "uploaded");
const DEFAULT_COVERS_DIR = path.join(BASE_DIR, "default-covers");
const LYRICS_DIR = path.join(BASE_DIR, "lyrics");
const DATA_PATH = path.join(BASE_DIR, "data.json");

const AUDIO_EXTS = new Set([".mp3", ".m4a", ".flac", ".wav", ".ogg"]);
const IMAGE_EXTS = new Set([".jpg", ".jpeg", ".png", ".webp"]);
const LYRIC_EXTS = new Set([".lrc", ".txt"]);
const SPECIAL_FOLDERS = new Set(["_albums", "_artists", "_playlists", "_default-covers"]);

dotenv.config({ path: path.join(BASE_DIR, ".env") });

function ensureWorkspaceDirs() {
  [INBOX_DIR, UPLOADED_DIR, DEFAULT_COVERS_DIR, LYRICS_DIR].forEach((dir) => {
    fs.mkdirSync(dir, { recursive: true });
  });
}

function configureCloudinary(isDryRun) {
  const cloudName = process.env.CLOUDINARY_CLOUD_NAME;
  const apiKey = process.env.CLOUDINARY_API_KEY;
  const apiSecret = process.env.CLOUDINARY_API_SECRET;
  if (!cloudName || !apiKey || !apiSecret) {
    if (isDryRun) return false;
    throw new Error(
      "Thiếu cấu hình Cloudinary trong scripts/firebase/.env.\n" +
        "Hãy copy .env.example thành .env và điền CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET."
    );
  }
  cloudinary.config({
    cloud_name: cloudName,
    api_key: apiKey,
    api_secret: apiSecret,
    secure: true
  });
  return true;
}

function walkFiles(dir) {
  if (!fs.existsSync(dir)) return [];
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...walkFiles(fullPath));
    } else if (entry.isFile()) {
      results.push(fullPath);
    }
  }
  return results;
}

function detectGenreFolder(filePath) {
  const rel = path.relative(INBOX_DIR, filePath);
  const parts = rel.split(path.sep);
  if (parts.length <= 1) return "";
  const topFolder = parts[0];
  if (SPECIAL_FOLDERS.has(topFolder.toLowerCase())) return "";
  return topFolder;
}

function findMatchingDefaultCover(genreId) {
  if (!fs.existsSync(DEFAULT_COVERS_DIR)) return null;
  const files = fs.readdirSync(DEFAULT_COVERS_DIR);
  const exact = files.find((f) => {
    const ext = path.extname(f).toLowerCase();
    return IMAGE_EXTS.has(ext) && slugify(path.basename(f, ext)) === genreId;
  });
  if (exact) return path.join(DEFAULT_COVERS_DIR, exact);

  const fallback = files.find((f) => {
    const ext = path.extname(f).toLowerCase();
    return IMAGE_EXTS.has(ext) && slugify(path.basename(f, ext)) === "default";
  });
  return fallback ? path.join(DEFAULT_COVERS_DIR, fallback) : null;
}

function uploadFileToCloudinary(filePath, options) {
  return cloudinary.uploader.upload(filePath, options).then((res) => res.secure_url);
}

function uploadBufferToCloudinary(buffer, options) {
  return new Promise((resolve, reject) => {
    const stream = cloudinary.uploader.upload_stream(options, (error, result) => {
      if (error) reject(error);
      else resolve(result.secure_url);
    });
    stream.end(buffer);
  });
}

async function fetchItunesMetadata(title, artistName) {
  try {
    const term = encodeURIComponent(`${title} ${artistName}`.trim());
    const res = await fetch(
      `https://itunes.apple.com/search?term=${term}&country=vn&entity=song&limit=3`,
      { signal: AbortSignal.timeout(8000) }
    );
    if (!res.ok) return null;
    const json = await res.json();
    const hit = json.results?.[0];
    if (!hit) return null;
    const artwork = hit.artworkUrl100
      ? String(hit.artworkUrl100).replace(/100x100bb/i, "600x600bb")
      : "";
    return {
      albumTitle: hit.collectionName || "",
      coverUrl: artwork,
      durationMs: typeof hit.trackTimeMillis === "number" ? hit.trackTimeMillis : 0,
      genre: hit.primaryGenreName || ""
    };
  } catch {
    return null;
  }
}

async function fetchSyncedLyricsFromLrclib(title, artistName) {
  try {
    const params = new URLSearchParams({
      track_name: title,
      artist_name: artistName
    });
    const getRes = await fetch(`https://lrclib.net/api/get?${params.toString()}`, {
      signal: AbortSignal.timeout(8000)
    });
    if (getRes.ok) {
      const data = await getRes.json();
      if (data.syncedLyrics) return String(data.syncedLyrics).trim();
      if (data.plainLyrics) return String(data.plainLyrics).trim();
    }

    const searchQuery = encodeURIComponent(`${title} ${artistName}`.trim());
    const searchRes = await fetch(`https://lrclib.net/api/search?q=${searchQuery}`, {
      signal: AbortSignal.timeout(8000)
    });
    if (!searchRes.ok) return "";
    const list = await searchRes.json();
    const first = Array.isArray(list) ? list[0] : null;
    return String(first?.syncedLyrics || first?.plainLyrics || "").trim();
  } catch {
    return "";
  }
}

function moveToUploaded(filePath) {
  const rel = path.relative(INBOX_DIR, filePath);
  const dest = path.join(UPLOADED_DIR, rel);
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.renameSync(filePath, dest);
}

function upsertJsonEntry(list, keyField, nextItem) {
  const idx = list.findIndex((item) => item[keyField] === nextItem[keyField]);
  if (idx >= 0) list[idx] = { ...list[idx], ...nextItem };
  else list.push(nextItem);
}

function loadLocalDataJson() {
  if (!fs.existsSync(DATA_PATH)) {
    return { genres: [], artists: [], albums: [], songs: [], playlists: [] };
  }
  return JSON.parse(fs.readFileSync(DATA_PATH, "utf8"));
}

async function run() {
  const args = process.argv.slice(2);
  const isDryRun = args.includes("--dry-run");
  const keepFiles = args.includes("--keep");
  const skipDataJsonSync = args.includes("--no-sync-data");
  const keyArg = args.find((arg) => !arg.startsWith("--"));

  ensureWorkspaceDirs();
  const hasCloudinary = configureCloudinary(isDryRun);
  const allFiles = walkFiles(INBOX_DIR);

  if (allFiles.length === 0) {
    console.log(
      `Thư mục inbox đang trống (${INBOX_DIR}).\n` +
        "Hãy thả file .mp3 (kèm ảnh .jpg/.webp và lời .lrc cùng tên nếu có) rồi chạy lại lệnh này."
    );
    return;
  }

  const audioFiles = [];
  const pairedImages = new Map();
  const pairedLyrics = new Map();
  const albumImages = new Map();
  const artistAvatars = new Map();
  const artistCovers = new Map();
  const playlistImages = new Map();

  for (const filePath of allFiles) {
    const ext = path.extname(filePath).toLowerCase();
    const baseName = path.basename(filePath, ext);
    const dirName = path.dirname(filePath);

    if (AUDIO_EXTS.has(ext)) {
      audioFiles.push(filePath);
      continue;
    }

    if (LYRIC_EXTS.has(ext)) {
      pairedLyrics.set(path.join(dirName, baseName).toLowerCase(), filePath);
      continue;
    }

    if (IMAGE_EXTS.has(ext)) {
      const sidecar = parseSidecarAssetName(baseName);
      if (!sidecar) {
        pairedImages.set(path.join(dirName, baseName).toLowerCase(), filePath);
      } else if (sidecar.type === "album") {
        const key = `${slugify(sidecar.albumTitle)}::${slugify(sidecar.artistName)}`;
        albumImages.set(key, filePath);
      } else if (sidecar.type === "artist_avatar") {
        artistAvatars.set(slugify(sidecar.artistName), filePath);
      } else if (sidecar.type === "artist_cover") {
        artistCovers.set(slugify(sidecar.artistName), filePath);
      } else if (sidecar.type === "playlist") {
        playlistImages.set(slugify(sidecar.playlistName), {
          name: sidecar.playlistName,
          filePath
        });
      }
    }
  }

  const db = isDryRun ? null : initFirestore(BASE_DIR, keyArg);
  const { parseFile } = await import("music-metadata");
  const localData = loadLocalDataJson();
  const processedFilesToMove = [];

  for (const audioPath of audioFiles) {
    const ext = path.extname(audioPath).toLowerCase();
    const baseName = path.basename(audioPath, ext);
    const keyBase = path.join(path.dirname(audioPath), baseName).toLowerCase();
    const folderGenre = detectGenreFolder(audioPath);
    const nameMeta = parseSongFilename(baseName);

    const parsed = await parseFile(audioPath, { duration: true });
    const common = parsed.common || {};
    const title = String(common.title || nameMeta.title).trim();
    const artistName = String(common.artist || nameMeta.artistName).trim();
    const embeddedPicture = common.picture?.[0] || null;
    let durationMs = parsed.format?.duration ? Math.round(parsed.format.duration * 1000) : 0;

    const genreInfo = normalizeGenre(
      folderGenre || (Array.isArray(common.genre) ? common.genre[0] : common.genre) || "V-Pop"
    );

    const artistSlug = slugify(artistName) || "nghe_si";
    const songSlug = `${slugify(title)}_${artistSlug}`;
    const artistId = `art_${artistSlug}`;
    const songId = `song_${songSlug}`;

    let albumTitle = String(common.album || title).trim();
    let lyricsText = "";
    const matchedLyricPath = pairedLyrics.get(keyBase);
    if (matchedLyricPath) {
      lyricsText = fs.readFileSync(matchedLyricPath, "utf8").replace(/\r\n/g, "\n").trim();
      processedFilesToMove.push(matchedLyricPath);
    } else {
      lyricsText = await fetchSyncedLyricsFromLrclib(title, artistName);
    }

    let itunesMeta = null;
    const matchedImagePath = pairedImages.get(keyBase);
    if (!matchedImagePath && !embeddedPicture) {
      itunesMeta = await fetchItunesMetadata(title, artistName);
      if (itunesMeta?.albumTitle && !common.album) albumTitle = itunesMeta.albumTitle;
      if (durationMs <= 0 && itunesMeta?.durationMs > 0) durationMs = itunesMeta.durationMs;
    }

    const albumSlug = `${slugify(albumTitle)}_${artistSlug}`;
    const albumId = `alb_${albumSlug}`;

    console.log(`\n▶ Đang xử lý: "${title}" - ${artistName} (${durationMs} ms, thể loại: ${genreInfo.name})`);

    let audioUrl = `[DRY-RUN] grandsoniq/songs/${songId}${ext}`;
    let coverUrl = `[DRY-RUN] grandsoniq/covers/cover_${songId}`;

    if (matchedImagePath) {
      processedFilesToMove.push(matchedImagePath);
    }

    if (!isDryRun && hasCloudinary) {
      audioUrl = await uploadFileToCloudinary(audioPath, {
        resource_type: "video",
        folder: "grandsoniq/songs",
        public_id: songId,
        overwrite: true
      });

      if (matchedImagePath) {
        coverUrl = await uploadFileToCloudinary(matchedImagePath, {
          resource_type: "image",
          folder: "grandsoniq/covers",
          public_id: `cover_${songId}`,
          overwrite: true
        });
      } else if (embeddedPicture?.data) {
        coverUrl = await uploadBufferToCloudinary(Buffer.from(embeddedPicture.data), {
          resource_type: "image",
          folder: "grandsoniq/covers",
          public_id: `cover_${songId}`,
          overwrite: true
        });
      } else if (itunesMeta?.coverUrl) {
        coverUrl = await uploadFileToCloudinary(itunesMeta.coverUrl, {
          resource_type: "image",
          folder: "grandsoniq/covers",
          public_id: `cover_${songId}`,
          overwrite: true
        });
      } else {
        const defaultCover = findMatchingDefaultCover(genreInfo.id);
        if (defaultCover) {
          coverUrl = await uploadFileToCloudinary(defaultCover, {
            resource_type: "image",
            folder: "grandsoniq/covers",
            public_id: `default_${genreInfo.id}`,
            overwrite: false
          });
        } else {
          coverUrl = "";
        }
      }
    }

    let artistAvatarUrl = coverUrl;
    let artistCoverUrl = coverUrl;
    const avatarPath = artistAvatars.get(artistSlug);
    const bannerPath = artistCovers.get(artistSlug);
    if (avatarPath) {
      processedFilesToMove.push(avatarPath);
      if (!isDryRun && hasCloudinary) {
        artistAvatarUrl = await uploadFileToCloudinary(avatarPath, {
          resource_type: "image",
          folder: "grandsoniq/artists",
          public_id: `${artistId}_avatar`,
          overwrite: true
        });
      }
    }
    if (bannerPath) {
      processedFilesToMove.push(bannerPath);
      if (!isDryRun && hasCloudinary) {
        artistCoverUrl = await uploadFileToCloudinary(bannerPath, {
          resource_type: "image",
          folder: "grandsoniq/artists",
          public_id: `${artistId}_cover`,
          overwrite: true
        });
      }
    }

    let albumCoverUrl = coverUrl;
    const matchedAlbumImg =
      albumImages.get(`${slugify(albumTitle)}::${artistSlug}`) ||
      albumImages.get(`${slugify(albumTitle)}::`);
    if (matchedAlbumImg) {
      processedFilesToMove.push(matchedAlbumImg);
      if (!isDryRun && hasCloudinary) {
        albumCoverUrl = await uploadFileToCloudinary(matchedAlbumImg, {
          resource_type: "image",
          folder: "grandsoniq/covers",
          public_id: `cover_${albumId}`,
          overwrite: true
        });
      }
    }

    const nowMs = Date.now();
    const genreDoc = buildGenreDoc(genreInfo);
    const artistDoc = buildArtistDoc({
      id: artistId,
      name: artistName,
      avatarUrl: artistAvatarUrl,
      coverUrl: artistCoverUrl
    });
    const albumDoc = buildAlbumDoc(
      {
        id: albumId,
        title: albumTitle,
        artistId,
        artistName,
        coverUrl: albumCoverUrl,
        songIds: [songId]
      },
      nowMs
    );
    const songDoc = buildSongDoc(
      {
        id: songId,
        title,
        artistId,
        artistName,
        albumId,
        genre: genreInfo.name,
        genreId: genreInfo.id,
        duration: durationMs,
        audioUrl,
        coverUrl,
        lyrics: lyricsText
      },
      BASE_DIR,
      nowMs
    );

    if (isDryRun) {
      console.log(
        `  [DRY-RUN] song=${songDoc.id}, artist=${artistDoc.id}, album=${albumDoc.id}, ` +
          `lyricsLines=${lyricsText ? lyricsText.split("\n").length : 0}, ` +
          `coverSource=${matchedImagePath ? "file" : embeddedPicture ? "mp3-tag" : itunesMeta?.coverUrl ? "itunes" : "default"}`
      );
    } else {
      await db.collection("genres").doc(genreDoc.id).set(genreDoc.data, { merge: true });

      const artistRef = db.collection("artists").doc(artistDoc.id);
      const existingArtist = await artistRef.get();
      if (existingArtist.exists) {
        const updates = {};
        if (avatarPath) updates.avatarUrl = artistAvatarUrl;
        if (bannerPath) updates.coverUrl = artistCoverUrl;
        if (Object.keys(updates).length > 0) await artistRef.set(updates, { merge: true });
      } else {
        await artistRef.set(artistDoc.data, { merge: true });
      }

      const albumRef = db.collection("albums").doc(albumDoc.id);
      const existingAlbum = await albumRef.get();
      if (existingAlbum.exists) {
        const albumUpdates = {
          songIds: admin.firestore.FieldValue.arrayUnion(songId)
        };
        if (matchedAlbumImg) albumUpdates.coverUrl = albumCoverUrl;
        await albumRef.set(albumUpdates, { merge: true });
      } else {
        await albumRef.set(albumDoc.data, { merge: true });
      }

      await db.collection("songs").doc(songDoc.id).set(songDoc.data, { merge: true });
      console.log(`  ✓ Đã lưu Firestore: songs/${songDoc.id}`);

      if (!skipDataJsonSync) {
        let lyricsFileRel = "";
        if (lyricsText) {
          lyricsFileRel = `lyrics/${songId}.lrc`;
          fs.writeFileSync(path.join(BASE_DIR, lyricsFileRel), `${lyricsText}\n`, "utf8");
        }
        upsertJsonEntry(localData.genres, "id", { id: genreDoc.id, ...genreDoc.data });
        upsertJsonEntry(localData.artists, "id", artistDoc.data);
        upsertJsonEntry(localData.albums, "id", {
          ...albumDoc.data,
          releaseDate: undefined
        });
        const existingAlbumJson = localData.albums.find((a) => a.id === albumId);
        if (existingAlbumJson) {
          existingAlbumJson.songIds = Array.from(new Set([...(existingAlbumJson.songIds || []), songId]));
        }
        upsertJsonEntry(localData.songs, "id", {
          id: songId,
          title,
          artistId,
          artistName,
          albumId,
          genre: genreInfo.name,
          genreId: genreInfo.id,
          mood: "Chill",
          duration: durationMs,
          playCount: songDoc.data.playCount,
          audioUrl,
          coverUrl,
          ...(lyricsFileRel ? { lyricsFile: lyricsFileRel } : { lyrics: "" }),
          isPremium: false
        });
      }
    }

    processedFilesToMove.push(audioPath);
  }

  for (const [, plInfo] of playlistImages.entries()) {
    const plId = `pl_${slugify(plInfo.name)}`;
    processedFilesToMove.push(plInfo.filePath);
    if (!isDryRun && hasCloudinary) {
      const plCoverUrl = await uploadFileToCloudinary(plInfo.filePath, {
        resource_type: "image",
        folder: "grandsoniq/covers",
        public_id: `cover_${plId}`,
        overwrite: true
      });
      const plDoc = buildPlaylistDoc({
        id: plId,
        name: plInfo.name,
        coverUrl: plCoverUrl,
        ownerId: "user_demo_01",
        isPublic: true
      });
      const plRef = db.collection("playlists").doc(plDoc.id);
      const existingPl = await plRef.get();
      if (existingPl.exists) {
        await plRef.set({ coverUrl: plCoverUrl, name: plInfo.name }, { merge: true });
      } else {
        await plRef.set(plDoc.data, { merge: true });
      }
      if (!skipDataJsonSync) {
        upsertJsonEntry(localData.playlists, "id", {
          id: plId,
          name: plInfo.name,
          description: plDoc.data.description,
          ownerId: "user_demo_01",
          ownerName: "GrandSoniq",
          coverUrl: plCoverUrl,
          category: "mood",
          songIds: existingPl.exists ? existingPl.data()?.songIds || [] : [],
          isPublic: true,
          isCollaborative: false
        });
      }
      console.log(`  ✓ Đã cập nhật ảnh bìa Playlist: playlists/${plId}`);
    } else if (isDryRun) {
      console.log(`  [DRY-RUN] Playlist cover: ${plId} <- ${path.basename(plInfo.filePath)}`);
    }
  }

  if (!isDryRun && !skipDataJsonSync) {
    localData.albums = (localData.albums || []).map(({ releaseDate, ...rest }) => rest);
    fs.writeFileSync(DATA_PATH, `${JSON.stringify(localData, null, 2)}\n`, "utf8");
    console.log(`\n✓ Đã đồng bộ lại scripts/firebase/data.json cho cả nhóm.`);
  }

  if (!isDryRun && !keepFiles) {
    for (const filePath of new Set(processedFilesToMove)) {
      if (fs.existsSync(filePath)) {
        moveToUploaded(filePath);
      }
    }
    console.log(`✓ Đã chuyển các file vừa xử lý sang scripts/firebase/uploaded/.`);
  }
}

run().catch((err) => {
  console.error("Lỗi auto-upload:", err.message || err);
  process.exit(1);
});
