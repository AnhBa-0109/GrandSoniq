const fs = require("fs");
const path = require("path");
const dotenv = require("dotenv");
const { v2: cloudinary } = require("cloudinary");
const {
  admin,
  slugify,
  uniqueStrings,
  resolveSongArtists,
  resolveUploadedArtists,
  cleanUploadedTitle,
  isJunkAlbumTitle,
  normalizeGenre,
  parseSongFilename,
  parseSidecarAssetName,
  parsePlaylistListContent,
  resolvePlaylistSongIds,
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
const PLAYLIST_LIST_EXTS = new Set([".txt", ".m3u"]);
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

function detectAlbumFolder(filePath) {
  const rel = path.relative(INBOX_DIR, filePath);
  const parts = rel.split(path.sep);
  if (parts.length >= 3 && parts[0].toLowerCase() === "_albums") {
    return parseSongFilename(parts[1]).title;
  }
  return "";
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

async function fetchItunesMetadata(title, artistNames) {
  const candidates = uniqueStrings([
    Array.isArray(artistNames) ? artistNames.join(" ") : artistNames,
    Array.isArray(artistNames) ? artistNames[0] : ""
  ]);
  for (const artistQuery of candidates) {
    try {
      const term = encodeURIComponent(`${title} ${artistQuery}`.trim());
      const res = await fetch(
        `https://itunes.apple.com/search?term=${term}&country=vn&entity=song&limit=3`,
        { signal: AbortSignal.timeout(8000) }
      );
      if (!res.ok) continue;
      const json = await res.json();
      const hit = json.results?.[0];
      if (!hit) continue;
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
      // Thử tiếp tên nghệ sĩ chính nếu truy vấn gộp bị timeout/lỗi
    }
  }
  return null;
}

async function fetchSyncedLyricsFromLrclib(title, artistNames) {
  const candidates = uniqueStrings([
    Array.isArray(artistNames) ? artistNames.join(", ") : artistNames,
    Array.isArray(artistNames) ? artistNames.join(" ") : "",
    Array.isArray(artistNames) ? artistNames[0] : ""
  ]);
  for (const artistQuery of candidates) {
    try {
      const params = new URLSearchParams({
        track_name: title,
        artist_name: artistQuery
      });
      const getRes = await fetch(`https://lrclib.net/api/get?${params.toString()}`, {
        signal: AbortSignal.timeout(8000)
      });
      if (getRes.ok) {
        const data = await getRes.json();
        if (data.syncedLyrics) return String(data.syncedLyrics).trim();
        if (data.plainLyrics) return String(data.plainLyrics).trim();
      }

      const searchQuery = encodeURIComponent(`${title} ${artistQuery}`.trim());
      const searchRes = await fetch(`https://lrclib.net/api/search?q=${searchQuery}`, {
        signal: AbortSignal.timeout(8000)
      });
      if (!searchRes.ok) continue;
      const list = await searchRes.json();
      const first = Array.isArray(list) ? list[0] : null;
      const found = String(first?.syncedLyrics || first?.plainLyrics || "").trim();
      if (found) return found;
    } catch {
      // Thử tiếp ứng viên tiếp theo
    }
  }
  return "";
}

function upsertArtistJsonPreserveExisting(list, entry) {
  const idx = list.findIndex((item) => item.id === entry.doc.id);
  if (idx < 0) {
    list.push(entry.doc.data);
    return;
  }
  const prev = list[idx];
  const next = { ...prev, name: entry.doc.data.name, nameLowercase: entry.doc.data.nameLowercase };
  if (entry.hasAvatar || (!prev.avatarUrl && entry.avatarUrl)) {
    next.avatarUrl = entry.avatarUrl;
  }
  if (entry.hasBanner || (!prev.coverUrl && entry.coverUrl)) {
    next.coverUrl = entry.coverUrl;
  }
  list[idx] = next;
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
  const parsed = JSON.parse(fs.readFileSync(DATA_PATH, "utf8"));
  return {
    genres: [],
    artists: [],
    albums: [],
    songs: [],
    playlists: [],
    ...parsed
  };
}

function ensurePlaylistEntry(playlistsMap, playlistName) {
  const cleanName = String(playlistName || "").trim();
  const key = slugify(cleanName);
  if (!key) return null;
  if (!playlistsMap.has(key)) {
    playlistsMap.set(key, {
      name: cleanName,
      imagePath: null,
      listPaths: []
    });
  }
  return playlistsMap.get(key);
}

function readCombinedPlaylistSpec(listPaths) {
  const combined = {
    description: "",
    category: "",
    genreRules: [],
    artistRules: [],
    includeAll: false,
    songQueries: []
  };
  for (const listPath of listPaths) {
    const spec = parsePlaylistListContent(fs.readFileSync(listPath, "utf8"));
    if (spec.description) combined.description = spec.description;
    if (spec.category) combined.category = spec.category;
    if (spec.includeAll) combined.includeAll = true;
    combined.genreRules.push(...spec.genreRules);
    combined.artistRules.push(...spec.artistRules);
    combined.songQueries.push(...spec.songQueries);
  }
  return combined;
}

async function run() {
  const args = process.argv.slice(2);
  const isDryRun = args.includes("--dry-run");
  const keepFiles = args.includes("--keep");
  const skipDataJsonSync = args.includes("--no-sync-data");
  const withAlbumsFlag = args.includes("--with-albums") || args.includes("--albums");
  const noAlbumFlag = args.includes("--no-album");
  const keyArg = args.find((arg) => !arg.startsWith("--"));

  ensureWorkspaceDirs();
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
  const playlistsMap = new Map();

  for (const filePath of allFiles) {
    const ext = path.extname(filePath).toLowerCase();
    const baseName = path.basename(filePath, ext);
    const dirName = path.dirname(filePath);
    const relTopFolder = path.relative(INBOX_DIR, filePath).split(path.sep)[0] || "";
    const isInPlaylistsFolder = relTopFolder.toLowerCase() === "_playlists";

    if (AUDIO_EXTS.has(ext)) {
      audioFiles.push(filePath);
      continue;
    }

    if (PLAYLIST_LIST_EXTS.has(ext)) {
      const sidecar = parseSidecarAssetName(baseName);
      if (sidecar?.type === "playlist" || isInPlaylistsFolder) {
        const playlistName = sidecar?.type === "playlist" ? sidecar.playlistName : baseName.trim();
        const entry = ensurePlaylistEntry(playlistsMap, playlistName);
        if (entry) entry.listPaths.push(filePath);
        continue;
      }
    }

    if (LYRIC_EXTS.has(ext)) {
      pairedLyrics.set(path.join(dirName, baseName).toLowerCase(), filePath);
      continue;
    }

    if (IMAGE_EXTS.has(ext)) {
      const sidecar = parseSidecarAssetName(baseName);
      if (!sidecar) {
        if (isInPlaylistsFolder) {
          const entry = ensurePlaylistEntry(playlistsMap, baseName.trim());
          if (entry) entry.imagePath = filePath;
        } else {
          pairedImages.set(path.join(dirName, baseName).toLowerCase(), filePath);
        }
      } else if (sidecar.type === "album") {
        const key = `${slugify(sidecar.albumTitle)}::${slugify(sidecar.artistName)}`;
        albumImages.set(key, filePath);
      } else if (sidecar.type === "artist_avatar") {
        artistAvatars.set(slugify(sidecar.artistName), filePath);
      } else if (sidecar.type === "artist_cover") {
        artistCovers.set(slugify(sidecar.artistName), filePath);
      } else if (sidecar.type === "playlist") {
        const entry = ensurePlaylistEntry(playlistsMap, sidecar.playlistName);
        if (entry) entry.imagePath = filePath;
      }
    }
  }

  const needsCloudinary =
    audioFiles.length > 0 || Array.from(playlistsMap.values()).some((pl) => Boolean(pl.imagePath));
  const hasCloudinary = configureCloudinary(isDryRun || !needsCloudinary);
  const db = isDryRun ? null : initFirestore(BASE_DIR, keyArg);
  const { parseFile } = await import("music-metadata");
  const localData = loadLocalDataJson();
  const processedFilesToMove = [];
  const uploadedArtistMedia = new Map();
  const songCatalogMap = new Map();
  for (const existingSong of localData.songs || []) {
    if (existingSong && existingSong.id) {
      const artistsMeta = resolveSongArtists(existingSong);
      songCatalogMap.set(existingSong.id, {
        ...existingSong,
        artistIds: artistsMeta.artistIds,
        artistNames: artistsMeta.artistNames,
        artistName: artistsMeta.artistName,
        playlistIds: uniqueStrings(existingSong.playlistIds)
      });
    }
  }

  if (!isDryRun && playlistsMap.size > 0) {
    const existingSongsSnap = await db.collection("songs").get();
    for (const doc of existingSongsSnap.docs) {
      const data = doc.data() || {};
      const id = data.id || doc.id;
      const prev = songCatalogMap.get(id) || {};
      const artistsMeta = resolveSongArtists({
        artistIds: data.artistIds || prev.artistIds,
        artistNames: data.artistNames || prev.artistNames,
        artistName: data.artistName || prev.artistName,
        artistId: data.artistId || prev.artistId
      });
      songCatalogMap.set(id, {
        id,
        title: data.title || prev.title || "",
        artistIds: artistsMeta.artistIds,
        artistNames: artistsMeta.artistNames,
        artistName: artistsMeta.artistName,
        genre: data.genre || prev.genre || "",
        genreId: data.genreId || prev.genreId || "",
        coverUrl: data.coverUrl || prev.coverUrl || "",
        playlistIds: uniqueStrings([...(prev.playlistIds || []), ...(data.playlistIds || [])]),
        filenameTitle: prev.filenameTitle,
        filenameArtistName: prev.filenameArtistName
      });
    }
  }

  for (const audioPath of audioFiles) {
    const ext = path.extname(audioPath).toLowerCase();
    const baseName = path.basename(audioPath, ext);
    const keyBase = path.join(path.dirname(audioPath), baseName).toLowerCase();
    const folderGenre = detectGenreFolder(audioPath);
    const folderAlbum = detectAlbumFolder(audioPath);
    const nameMeta = parseSongFilename(baseName);

    const parsed = await parseFile(audioPath, { duration: true });
    const common = parsed.common || {};
    const songArtistMeta = resolveUploadedArtists(common, baseName, nameMeta);
    const { artistIds, artistNames, artistName, primaryArtistId } = songArtistMeta;
    const title = cleanUploadedTitle(common.title, nameMeta.title, artistNames);
    const primaryArtistSlug = slugify(artistNames[0] || artistName) || "nghe_si";
    const embeddedPicture = common.picture?.[0] || null;
    let durationMs = parsed.format?.duration ? Math.round(parsed.format.duration * 1000) : 0;

    const genreInfo = normalizeGenre(
      folderGenre || (Array.isArray(common.genre) ? common.genre[0] : common.genre) || "V-Pop"
    );

    const artistSlug = slugify(artistName) || "nghe_si";
    const songSlug = `${slugify(title)}_${artistSlug}`;
    const songId = `song_${songSlug}`;

    let lyricsText = "";
    const matchedLyricPath = pairedLyrics.get(keyBase);
    if (matchedLyricPath) {
      lyricsText = fs.readFileSync(matchedLyricPath, "utf8").replace(/\r\n/g, "\n").trim();
      processedFilesToMove.push(matchedLyricPath);
    } else {
      lyricsText = await fetchSyncedLyricsFromLrclib(title, artistNames);
    }

    let itunesMeta = null;
    const matchedImagePath = pairedImages.get(keyBase);
    if (!matchedImagePath && !embeddedPicture) {
      itunesMeta = await fetchItunesMetadata(title, artistNames);
      if (durationMs <= 0 && itunesMeta?.durationMs > 0) durationMs = itunesMeta.durationMs;
    }

    const rawTagAlbum = !isJunkAlbumTitle(common.album, title) ? String(common.album || "").trim() : "";
    const rawItunesAlbum = !isJunkAlbumTitle(itunesMeta?.albumTitle, title)
      ? String(itunesMeta?.albumTitle || "").trim()
      : "";
    const candidateAlbumTitle = folderAlbum || rawTagAlbum || rawItunesAlbum;
    const matchedAlbumImg = candidateAlbumTitle
      ? albumImages.get(`${slugify(candidateAlbumTitle)}::${primaryArtistSlug}`) ||
        albumImages.get(`${slugify(candidateAlbumTitle)}::${artistSlug}`) ||
        albumImages.get(`${slugify(candidateAlbumTitle)}::`)
      : null;

    const shouldAttachAlbum =
      !noAlbumFlag &&
      Boolean(
        folderAlbum ||
          matchedAlbumImg ||
          (withAlbumsFlag && candidateAlbumTitle)
      );
    const albumTitle = shouldAttachAlbum ? candidateAlbumTitle : "";
    const albumId = albumTitle ? `alb_${slugify(albumTitle)}_${primaryArtistSlug}` : "";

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

    const artistEntries = [];
    for (let i = 0; i < artistIds.length; i++) {
      const singleArtistId = artistIds[i];
      const singleArtistName = artistNames[i];
      const singleArtistSlug = slugify(singleArtistName) || singleArtistId.replace(/^art_/, "");
      const avatarPath = artistAvatars.get(singleArtistSlug);
      const bannerPath = artistCovers.get(singleArtistSlug);

      let singleAvatarUrl = coverUrl;
      let singleCoverUrl = coverUrl;
      const cachedMedia = uploadedArtistMedia.get(singleArtistId) || {};

      if (avatarPath) {
        processedFilesToMove.push(avatarPath);
        if (cachedMedia.avatarUrl) {
          singleAvatarUrl = cachedMedia.avatarUrl;
        } else if (!isDryRun && hasCloudinary) {
          singleAvatarUrl = await uploadFileToCloudinary(avatarPath, {
            resource_type: "image",
            folder: "grandsoniq/artists",
            public_id: `${singleArtistId}_avatar`,
            overwrite: true
          });
          cachedMedia.avatarUrl = singleAvatarUrl;
        }
      }
      if (bannerPath) {
        processedFilesToMove.push(bannerPath);
        if (cachedMedia.coverUrl) {
          singleCoverUrl = cachedMedia.coverUrl;
        } else if (!isDryRun && hasCloudinary) {
          singleCoverUrl = await uploadFileToCloudinary(bannerPath, {
            resource_type: "image",
            folder: "grandsoniq/artists",
            public_id: `${singleArtistId}_cover`,
            overwrite: true
          });
          cachedMedia.coverUrl = singleCoverUrl;
        }
      }
      if (avatarPath || bannerPath) {
        uploadedArtistMedia.set(singleArtistId, cachedMedia);
      }

      artistEntries.push({
        doc: buildArtistDoc({
          id: singleArtistId,
          name: singleArtistName,
          avatarUrl: singleAvatarUrl,
          coverUrl: singleCoverUrl
        }),
        hasAvatar: Boolean(avatarPath),
        hasBanner: Boolean(bannerPath),
        avatarUrl: singleAvatarUrl,
        coverUrl: singleCoverUrl
      });
    }

    let albumCoverUrl = coverUrl;
    if (shouldAttachAlbum && matchedAlbumImg) {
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
    const albumDoc = shouldAttachAlbum && albumId
      ? buildAlbumDoc(
          {
            id: albumId,
            title: albumTitle,
            artistId: primaryArtistId,
            artistName,
            coverUrl: albumCoverUrl,
            songIds: [songId]
          },
          nowMs
        )
      : null;
    const localSongExisting = (localData.songs || []).find((s) => s.id === songId);
    const basePlaylistIds = uniqueStrings(localSongExisting?.playlistIds);
    const songDoc = buildSongDoc(
      {
        id: songId,
        title,
        artistIds,
        artistNames,
        artistName,
        albumId,
        playlistIds: basePlaylistIds,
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
        `  [DRY-RUN] song=${songDoc.id}, artists=[${artistIds.join(", ")}], album=${albumDoc ? albumDoc.id : "none"}, ` +
          `lyricsLines=${lyricsText ? lyricsText.split("\n").length : 0}, ` +
          `coverSource=${matchedImagePath ? "file" : embeddedPicture ? "mp3-tag" : itunesMeta?.coverUrl ? "itunes" : "default"}`
      );
    } else {
      await db.collection("genres").doc(genreDoc.id).set(genreDoc.data, { merge: true });

      for (const entry of artistEntries) {
        const artistRef = db.collection("artists").doc(entry.doc.id);
        const existingArtist = await artistRef.get();
        if (existingArtist.exists) {
          const prevArtist = existingArtist.data() || {};
          const updates = {};
          if (entry.hasAvatar || (!prevArtist.avatarUrl && entry.avatarUrl)) {
            updates.avatarUrl = entry.avatarUrl;
          }
          if (entry.hasBanner || (!prevArtist.coverUrl && entry.coverUrl)) {
            updates.coverUrl = entry.coverUrl;
          }
          if (Object.keys(updates).length > 0) await artistRef.set(updates, { merge: true });
        } else {
          await artistRef.set(entry.doc.data, { merge: true });
        }
      }

      if (albumDoc) {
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
      }

      const songRef = db.collection("songs").doc(songDoc.id);
      const existingSongSnap = await songRef.get();
      const existingSongData = existingSongSnap.exists ? existingSongSnap.data() || {} : {};
      const mergedPlaylistIds = uniqueStrings([
        ...(existingSongData.playlistIds || []),
        ...basePlaylistIds
      ]);
      songDoc.data.playlistIds = mergedPlaylistIds;

      const songWritePayload = { ...songDoc.data };
      if (existingSongSnap.exists && Object.prototype.hasOwnProperty.call(existingSongData, "artistId")) {
        songWritePayload.artistId = admin.firestore.FieldValue.delete();
      }
      await songRef.set(songWritePayload, { merge: true });
      console.log(`  ✓ Đã lưu Firestore: songs/${songDoc.id} (${artistIds.length} nghệ sĩ)`);

      if (!skipDataJsonSync) {
        let lyricsFileRel = "";
        if (lyricsText) {
          lyricsFileRel = `lyrics/${songId}.lrc`;
          fs.writeFileSync(path.join(BASE_DIR, lyricsFileRel), `${lyricsText}\n`, "utf8");
        }
        upsertJsonEntry(localData.genres, "id", { id: genreDoc.id, ...genreDoc.data });
        for (const entry of artistEntries) {
          upsertArtistJsonPreserveExisting(localData.artists, entry);
        }
        if (albumDoc) {
          const prevAlbumJson = (localData.albums || []).find((a) => a.id === albumId);
          const mergedSongIds = Array.from(new Set([...(prevAlbumJson?.songIds || []), songId]));
          upsertJsonEntry(localData.albums, "id", {
            ...albumDoc.data,
            artistName: prevAlbumJson?.artistName || albumDoc.data.artistName,
            coverUrl: matchedAlbumImg ? albumCoverUrl : (prevAlbumJson?.coverUrl || albumCoverUrl),
            songIds: mergedSongIds,
            releaseDate: undefined
          });
        }
        upsertJsonEntry(localData.songs, "id", {
          id: songId,
          title,
          artistIds,
          artistNames,
          artistName,
          albumId,
          playlistIds: mergedPlaylistIds,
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
        const savedSongEntry = localData.songs.find((s) => s.id === songId);
        if (savedSongEntry) delete savedSongEntry.artistId;
      }
    }

    songCatalogMap.set(songId, {
      id: songId,
      title,
      artistIds,
      artistNames,
      artistName,
      genre: genreInfo.name,
      genreId: genreInfo.id,
      coverUrl: isDryRun ? "" : coverUrl,
      playlistIds: songDoc.data.playlistIds,
      filenameTitle: nameMeta.title,
      filenameArtistName: nameMeta.artistName
    });

    processedFilesToMove.push(audioPath);
  }

  const songCatalog = Array.from(songCatalogMap.values());
  for (const [, plInfo] of playlistsMap.entries()) {
    const plId = `pl_${slugify(plInfo.name)}`;
    if (plInfo.imagePath) processedFilesToMove.push(plInfo.imagePath);
    for (const listPath of plInfo.listPaths) {
      processedFilesToMove.push(listPath);
    }

    const spec = readCombinedPlaylistSpec(plInfo.listPaths);
    const resolved =
      plInfo.listPaths.length > 0
        ? resolvePlaylistSongIds(spec, songCatalog)
        : { songIds: [], unmatched: [], ambiguous: [] };

    if (resolved.unmatched.length > 0) {
      console.warn(
        `  ⚠ Playlist "${plInfo.name}" không tìm thấy ${resolved.unmatched.length} bài: ${resolved.unmatched.join(" | ")}`
      );
    }
    for (const amb of resolved.ambiguous) {
      console.warn(
        `  ⚠ Playlist "${plInfo.name}" bị trùng tên "${amb.query}", hãy ghi rõ "<Tên Bài> - <Nghệ Sĩ>": ${amb.candidates.join("; ")}`
      );
    }

    if (isDryRun) {
      console.log(
        `  [DRY-RUN] Playlist ${plId} ("${plInfo.name}"): ` +
          `cover=${plInfo.imagePath ? path.basename(plInfo.imagePath) : "giữ cũ/fallback"}, ` +
          `listFiles=${plInfo.listPaths.length}, matchedSongs=${resolved.songIds.length}` +
          (resolved.songIds.length ? ` [${resolved.songIds.join(", ")}]` : "")
      );
      continue;
    }

    const plRef = db.collection("playlists").doc(plId);
    const existingPl = await plRef.get();
    const existingPlData = existingPl.exists ? existingPl.data() || {} : {};
    const localExisting = (localData.playlists || []).find((p) => p.id === plId);

    let plCoverUrl = existingPlData.coverUrl || localExisting?.coverUrl || "";
    if (plInfo.imagePath && hasCloudinary) {
      plCoverUrl = await uploadFileToCloudinary(plInfo.imagePath, {
        resource_type: "image",
        folder: "grandsoniq/covers",
        public_id: `cover_${plId}`,
        overwrite: true
      });
    } else if (!plCoverUrl && resolved.songIds.length > 0) {
      const firstSong = songCatalogMap.get(resolved.songIds[0]);
      if (firstSong?.coverUrl) plCoverUrl = firstSong.coverUrl;
    }

    const plDoc = buildPlaylistDoc({
      id: plId,
      name: plInfo.name,
      description: spec.description || existingPlData.description || localExisting?.description,
      category: spec.category || existingPlData.category || localExisting?.category || "mood",
      coverUrl: plCoverUrl,
      songIds: resolved.songIds,
      ownerId: existingPlData.ownerId || localExisting?.ownerId || "user_demo_01",
      ownerName: existingPlData.ownerName || localExisting?.ownerName || "GrandSoniq",
      isPublic:
        existingPlData.isPublic !== undefined
          ? existingPlData.isPublic
          : localExisting?.isPublic !== undefined
            ? localExisting.isPublic
            : true,
      isCollaborative:
        existingPlData.isCollaborative !== undefined
          ? existingPlData.isCollaborative
          : Boolean(localExisting?.isCollaborative)
    });

    if (existingPl.exists) {
      const updates = { name: plInfo.name };
      if (plInfo.imagePath || (!existingPlData.coverUrl && plCoverUrl)) {
        updates.coverUrl = plCoverUrl;
      }
      if (spec.description) updates.description = spec.description;
      if (spec.category) updates.category = spec.category;
      if (resolved.songIds.length > 0) {
        updates.songIds = admin.firestore.FieldValue.arrayUnion(...resolved.songIds);
      }
      await plRef.set(updates, { merge: true });
    } else {
      await plRef.set(plDoc.data, { merge: true });
    }

    if (resolved.songIds.length > 0) {
      const songRefs = resolved.songIds.map((songId) => db.collection("songs").doc(songId));
      const existingSongSnaps = await db.getAll(...songRefs);
      const BATCH_LIMIT = 400;
      const existingRefs = existingSongSnaps.filter((snap) => snap.exists).map((snap) => snap.ref);
      for (let i = 0; i < existingRefs.length; i += BATCH_LIMIT) {
        const batch = db.batch();
        for (const songRef of existingRefs.slice(i, i + BATCH_LIMIT)) {
          batch.update(songRef, {
            playlistIds: admin.firestore.FieldValue.arrayUnion(plId)
          });
        }
        await batch.commit();
      }
      for (const songId of resolved.songIds) {
        const catEntry = songCatalogMap.get(songId);
        if (catEntry) {
          catEntry.playlistIds = uniqueStrings([...(catEntry.playlistIds || []), plId]);
        }
      }
    }

    if (!skipDataJsonSync) {
      const baseSongIds = existingPl.exists
        ? existingPlData.songIds || []
        : localExisting?.songIds || [];
      const mergedSongIds = Array.from(new Set([...baseSongIds, ...resolved.songIds]));
      upsertJsonEntry(localData.playlists, "id", {
        id: plId,
        name: plInfo.name,
        description: plDoc.data.description,
        ownerId: plDoc.data.ownerId,
        ownerName: plDoc.data.ownerName,
        coverUrl: plCoverUrl,
        category: plDoc.data.category,
        songIds: mergedSongIds,
        isPublic: plDoc.data.isPublic,
        isCollaborative: plDoc.data.isCollaborative
      });
      for (const songId of mergedSongIds) {
        const localSong = (localData.songs || []).find((s) => s.id === songId);
        if (localSong) {
          localSong.playlistIds = uniqueStrings([...(localSong.playlistIds || []), plId]);
        }
      }
    }

    console.log(
      `  ✓ Đã cập nhật Playlist 2 chiều: playlists/${plId} (+${resolved.songIds.length} bài khớp)`
    );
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
