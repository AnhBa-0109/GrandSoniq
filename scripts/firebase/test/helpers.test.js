const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const {
  slugify,
  splitArtistNames,
  resolveSongArtists,
  resolveUploadedArtists,
  cleanUploadedTitle,
  isJunkAlbumTitle,
  syncPlaylistLinksInCatalog,
  normalizeGenre,
  parseAudioQualityFromFilename,
  groupAudioFilesByTrack,
  findUntypedAudioFiles,
  parseSongFilename,
  parseSidecarAssetName,
  parsePlaylistListContent,
  resolvePlaylistSongIds,
  buildSongDoc,
  buildArtistDoc,
  buildAlbumDoc,
  buildPlaylistDoc
} = require("../lib/helpers");
const {
  extractSongNotificationInput,
  extractAlbumNotificationInput,
  notifyReleaseToFollowers,
  handleNotifyReleaseHttpRequest
} = require("../lib/releaseNotifier");

test("slugify removes Vietnamese diacritics and symbols cleanly", () => {
  assert.equal(slugify("Đêm Mưa Phố"), "dem_mua_pho");
  assert.equal(slugify("Đường Về Nhà - An Nhiên"), "duong_ve_nha_an_nhien");
  assert.equal(slugify("Top V-Pop Nổi Bật"), "top_v_pop_noi_bat");
});

test("normalizeGenre maps common Vietnamese and English labels consistently", () => {
  assert.deepEqual(normalizeGenre("V-Pop"), { id: "vpop", name: "V-Pop" });
  assert.deepEqual(normalizeGenre("Ballad"), { id: "ballad", name: "Ballad" });
  assert.deepEqual(normalizeGenre("Lo-fi"), { id: "chill", name: "Chill" });
  assert.deepEqual(normalizeGenre("Jazz"), { id: "jazz", name: "Jazz" });
});

test("parseSongFilename splits Title - Artist cleanly", () => {
  assert.deepEqual(parseSongFilename("Sau Cơn Mưa - An Nhiên"), {
    title: "Sau Cơn Mưa",
    artistName: "An Nhiên"
  });
  assert.deepEqual(parseSongFilename("BaiHatDon"), {
    title: "BaiHatDon",
    artistName: "Nghệ sĩ"
  });
});

test("parseSidecarAssetName identifies album, artist avatar/cover, and playlist assets", () => {
  assert.deepEqual(parseSidecarAssetName("Album - Đường Về - An Nhiên"), {
    type: "album",
    albumTitle: "Đường Về",
    artistName: "An Nhiên"
  });
  assert.deepEqual(parseSidecarAssetName("Artist - An Nhiên - avatar"), {
    type: "artist_avatar",
    artistName: "An Nhiên"
  });
  assert.deepEqual(parseSidecarAssetName("Artist - An Nhiên - cover"), {
    type: "artist_cover",
    artistName: "An Nhiên"
  });
  assert.deepEqual(parseSidecarAssetName("Playlist - Top V-Pop Nổi Bật"), {
    type: "playlist",
    playlistName: "Top V-Pop Nổi Bật"
  });
  assert.equal(parseSidecarAssetName("Sau Cơn Mưa - An Nhiên"), null);
});

test("builders produce Firestore-compatible schemas matching app mappers", () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "grandsoniq-seed-test-"));
  try {
    const lyricsDir = path.join(tmpDir, "lyrics");
    fs.mkdirSync(lyricsDir, { recursive: true });
    fs.writeFileSync(
      path.join(lyricsDir, "song_test_artist.lrc"),
      "[00:05.00]Câu hát mở đầu\n[00:12.50]Câu hát tiếp theo\n",
      "utf8"
    );

    const artist = buildArtistDoc({ name: "An Nhiên", avatarUrl: "https://cdn/av.webp" });
    assert.equal(artist.id, "art_an_nhien");
    assert.equal(artist.data.coverUrl, "https://cdn/av.webp");

    const album = buildAlbumDoc({ title: "Đường Về", artistName: "An Nhiên", songIds: ["s1"] }, 1000);
    assert.equal(album.id, "alb_duong_ve_an_nhien");
    assert.equal(album.data.artistId, "art_an_nhien");

    const song = buildSongDoc(
      {
        id: "song_test_artist",
        title: "Bài Test",
        artistName: "An Nhiên",
        audioUrl: "https://cdn/test.mp3",
        duration: 210000,
        lyricsFile: "lyrics/song_test_artist.lrc"
      },
      tmpDir,
      2000
    );
    assert.equal(song.data.audioUrls.high, "https://cdn/test.mp3");
    assert.equal(song.data.audioUrls.normal, "");
    assert.equal(song.data.audioUrls.lossless, "");
    assert.deepEqual(song.data.artistIds, ["art_an_nhien"]);
    assert.deepEqual(song.data.artistNames, ["An Nhiên"]);
    assert.equal(song.data.artistName, "An Nhiên");
    assert.deepEqual(song.data.playlistIds, []);
    assert.equal(Object.hasOwn(song.data, "artistId"), false);
    assert.match(song.data.lyrics, /\[00:05\.00\]Câu hát mở đầu/);

    const collabAlbum = buildAlbumDoc(
      { title: "Single Chung", artistName: "HIEUTHUHAI, marzuz", songIds: ["song_1"] },
      2500
    );
    assert.equal(collabAlbum.id, "alb_single_chung_hieuthuhai");
    assert.equal(collabAlbum.data.artistId, "art_hieuthuhai");
    assert.equal(collabAlbum.data.artistName, "HIEUTHUHAI, marzuz");

    const playlist = buildPlaylistDoc({ name: "Top V-Pop Nổi Bật" }, 3000);
    assert.equal(playlist.id, "pl_top_v_pop_noi_bat");
    assert.equal(playlist.data.isPublic, true);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});

test("parsePlaylistListContent parses directives, comments, BOM, and song queries", () => {
  const raw =
    "\uFEFF# Danh sách mẫu\r\n" +
    "@description: Tuyển chọn nhạc Việt hot\r\n" +
    "@category: top\r\n" +
    "@genre: Rap\r\n" +
    "@artist: buitruonglinh\r\n" +
    "\r\n" +
    "Exit Sign - HIEUTHUHAI.mp3\r\n" +
    "Mất Kết Nối\r\n" +
    "song_luu_nien_jack_j97\r\n";

  const parsed = parsePlaylistListContent(raw);
  assert.equal(parsed.description, "Tuyển chọn nhạc Việt hot");
  assert.equal(parsed.category, "top");
  assert.deepEqual(parsed.genreRules, ["rap"]);
  assert.deepEqual(parsed.artistRules, ["buitruonglinh"]);
  assert.equal(parsed.includeAll, false);
  assert.deepEqual(parsed.songQueries, [
    "Exit Sign - HIEUTHUHAI.mp3",
    "Mất Kết Nối",
    "song_luu_nien_jack_j97"
  ]);
});

test("resolvePlaylistSongIds matches songs by rules, id, title-artist, filename, and flags ambiguous or missing entries", () => {
  const catalog = [
    {
      id: "song_exit_sign_hieuthuhai_marzuz",
      title: "Exit Sign",
      artistName: "HIEUTHUHAI, marzuz",
      artistId: "art_hieuthuhai_marzuz",
      genreId: "rap",
      filenameTitle: "Exit Sign",
      filenameArtistName: "HIEUTHUHAI"
    },
    {
      id: "song_gio_thi_buitruonglinh",
      title: "Giờ Thì",
      artistName: "buitruonglinh",
      artistId: "art_buitruonglinh",
      genreId: "ballad"
    },
    {
      id: "song_mat_ket_noi_duong_domic",
      title: "Mất Kết Nối",
      artistName: "Dương Domic",
      artistId: "art_duong_domic",
      genreId: "ballad"
    },
    {
      id: "song_tim_em_hngle_feat_bao_anh",
      title: "Tìm Em",
      artistName: "Hngle feat. Bảo Anh",
      artistId: "art_hngle_feat_bao_anh",
      genreId: "vpop"
    },
    {
      id: "song_tim_em_an_nhien",
      title: "Tìm Em",
      artistName: "An Nhiên",
      artistId: "art_an_nhien",
      genreId: "indie"
    }
  ];

  const spec = parsePlaylistListContent(
    [
      "@genre: Rap / Hip-Hop",
      "@artist: An",
      "Exit Sign - HIEUTHUHAI.mp3",
      "Giờ Thì",
      "song_mat_ket_noi_duong_domic",
      "Tìm Em - Hngle",
      "Tìm Em",
      "Bài Không Tồn Tại"
    ].join("\n")
  );

  const resolved = resolvePlaylistSongIds(spec, catalog);
  assert.deepEqual(resolved.songIds, [
    "song_exit_sign_hieuthuhai_marzuz",
    "song_gio_thi_buitruonglinh",
    "song_mat_ket_noi_duong_domic",
    "song_tim_em_hngle_feat_bao_anh"
  ]);
  assert.equal(resolved.ambiguous.length, 1);
  assert.equal(resolved.ambiguous[0].query, "Tìm Em");
  assert.deepEqual(resolved.unmatched, ["Bài Không Tồn Tại"]);
});

test("splitArtistNames & resolveSongArtists handle collaborations without splitting hyphenated names", () => {
  assert.deepEqual(splitArtistNames("Jack - J97"), ["Jack - J97"]);
  assert.deepEqual(splitArtistNames("HIEUTHUHAI, marzuz"), ["HIEUTHUHAI", "marzuz"]);
  assert.deepEqual(splitArtistNames("Hngle (feat. Bảo Anh)"), ["Hngle", "Bảo Anh"]);
  assert.deepEqual(splitArtistNames("Sơn Tùng M-TP [ft. Snoop Dogg]"), [
    "Sơn Tùng M-TP",
    "Snoop Dogg"
  ]);
  assert.deepEqual(
    splitArtistNames("HIEUTHUHAI/marzuz × Dương Domic featuring Wren Evans"),
    ["HIEUTHUHAI", "marzuz", "Dương Domic", "Wren Evans"]
  );
  assert.deepEqual(splitArtistNames("Hngle feat. Bảo Anh & Dương Domic x Wren Evans"), [
    "Hngle",
    "Bảo Anh",
    "Dương Domic",
    "Wren Evans"
  ]);

  const resolved = resolveSongArtists({ artistName: "HIEUTHUHAI, marzuz" });
  assert.deepEqual(resolved.artistIds, ["art_hieuthuhai", "art_marzuz"]);
  assert.deepEqual(resolved.artistNames, ["HIEUTHUHAI", "marzuz"]);
  assert.equal(resolved.artistName, "HIEUTHUHAI, marzuz");
  assert.equal(resolved.primaryArtistId, "art_hieuthuhai");

  const fromCollab = buildSongDoc(
    {
      title: "Exit Sign",
      artistName: "HIEUTHUHAI, marzuz",
      playlistIds: ["pl_top", "pl_top"],
      audioUrl: "https://cdn/exit.mp3"
    },
    os.tmpdir(),
    5000
  );
  assert.equal(fromCollab.id, "song_exit_sign_hieuthuhai_marzuz");
  assert.deepEqual(fromCollab.data.artistIds, ["art_hieuthuhai", "art_marzuz"]);
  assert.deepEqual(fromCollab.data.artistNames, ["HIEUTHUHAI", "marzuz"]);
  assert.deepEqual(fromCollab.data.playlistIds, ["pl_top"]);
  assert.equal(Object.hasOwn(fromCollab.data, "artistId"), false);
});

test("resolvePlaylistSongIds matches featured artists by artistIds and syncPlaylistLinksInCatalog syncs two-way", () => {
  const catalog = [
    {
      id: "song_exit_sign_hieuthuhai_marzuz",
      title: "Exit Sign",
      artistIds: ["art_hieuthuhai", "art_marzuz"],
      artistNames: ["HIEUTHUHAI", "marzuz"],
      artistName: "HIEUTHUHAI, marzuz",
      genreId: "rap"
    }
  ];

  const byFeaturedRule = resolvePlaylistSongIds(
    parsePlaylistListContent("@artist: marzuz"),
    catalog
  );
  assert.deepEqual(byFeaturedRule.songIds, ["song_exit_sign_hieuthuhai_marzuz"]);

  const byFeaturedPair = resolvePlaylistSongIds(
    parsePlaylistListContent("Exit Sign - marzuz"),
    catalog
  );
  assert.deepEqual(byFeaturedPair.songIds, ["song_exit_sign_hieuthuhai_marzuz"]);

  const synced = syncPlaylistLinksInCatalog(
    [
      { id: "s1", playlistIds: ["pl_b"] },
      { id: "s2" }
    ],
    [
      { id: "pl_a", songIds: ["s1", "s2"] },
      { id: "pl_b", songIds: [] }
    ]
  );
  assert.deepEqual(synced.songs[0].playlistIds, ["pl_a", "pl_b"]);
  assert.deepEqual(synced.songs[1].playlistIds, ["pl_a"]);
  assert.deepEqual(synced.playlists[1].songIds, ["s1"]);
});

test("cleanUploadedTitle, isJunkAlbumTitle, and resolveUploadedArtists sanitize dirty MP3 tags", () => {
  assert.equal(cleanUploadedTitle("Lạ Lùng - Vũ", "Lạ Lùng", ["Vũ"]), "Lạ Lùng");
  assert.equal(
    cleanUploadedTitle("Nơi Này Có Anh - Sơn Tùng M-TP", "Nơi Này Có Anh", ["Sơn Tùng M-TP"]),
    "Nơi Này Có Anh"
  );
  assert.equal(
    cleanUploadedTitle("De Mi Noi Cho Ma Nghe", "Để Mị Nói Cho Mà Nghe", ["Hoàng Thùy Linh"]),
    "Để Mị Nói Cho Mà Nghe"
  );

  assert.equal(isJunkAlbumTitle("NhacCuaTui.com", "Mình Yêu Nhau Đi"), true);
  assert.equal(isJunkAlbumTitle("Bùa Yêu", "Bùa Yêu"), true);
  assert.equal(isJunkAlbumTitle("Single", "Bùa Yêu"), true);
  assert.equal(isJunkAlbumTitle("Tuyển tập buitruonglinh", "Giờ Thì"), false);

  const vnMeta = resolveUploadedArtists(
    { artist: "Hoang Thuy Linh" },
    "Để Mị Nói Cho Mà Nghe - Hoàng Thùy Linh"
  );
  assert.deepEqual(vnMeta.artistNames, ["Hoàng Thùy Linh"]);

  const multiMeta = resolveUploadedArtists(
    { artist: "Tóc Tiên" },
    "Có Ai Thương Em Như Anh - Tóc Tiên, Touliver"
  );
  assert.deepEqual(multiMeta.artistIds, ["art_toc_tien", "art_touliver"]);
});

test("parseAudioQualityFromFilename & groupAudioFilesByTrack group multi-quality tracks cleanly", () => {
  assert.deepEqual(parseAudioQualityFromFilename("Sau Cơn Mưa - An Nhiên [128]", ".mp3"), {
    cleanBasename: "Sau Cơn Mưa - An Nhiên",
    explicitTier: "normal"
  });
  assert.deepEqual(parseAudioQualityFromFilename("Sau Cơn Mưa - An Nhiên (320k)", ".mp3"), {
    cleanBasename: "Sau Cơn Mưa - An Nhiên",
    explicitTier: "high"
  });
  assert.deepEqual(parseAudioQualityFromFilename("Sau Cơn Mưa - An Nhiên", ".flac"), {
    cleanBasename: "Sau Cơn Mưa - An Nhiên",
    explicitTier: "lossless"
  });
  assert.deepEqual(parseAudioQualityFromFilename("Sau Cơn Mưa - An Nhiên [lossless]", ".flac"), {
    cleanBasename: "Sau Cơn Mưa - An Nhiên",
    explicitTier: "lossless"
  });
  assert.deepEqual(parseAudioQualityFromFilename("Sau Cơn Mưa - An Nhiên", ".mp3"), {
    cleanBasename: "Sau Cơn Mưa - An Nhiên",
    explicitTier: null
  });

  const grouped = groupAudioFilesByTrack([
    "inbox/Ballad/Sau Cơn Mưa - An Nhiên [128].mp3",
    "inbox/Ballad/Sau Cơn Mưa - An Nhiên [320].mp3",
    "inbox/Ballad/Sau Cơn Mưa - An Nhiên.flac",
    "inbox/V-Pop/Bài Khác - Ca Sĩ B.mp3",
    "inbox/V-Pop/Bài Thiếu Hậu Tố - Ca Sĩ C [128].mp3",
    "inbox/V-Pop/Bài Thiếu Hậu Tố - Ca Sĩ C.mp3"
  ]);

  assert.equal(grouped.length, 3);
  assert.equal(grouped[0].cleanBasename, "Sau Cơn Mưa - An Nhiên");
  assert.equal(grouped[0].allPaths.length, 3);
  assert.equal(grouped[0].files.normal, "inbox/Ballad/Sau Cơn Mưa - An Nhiên [128].mp3");
  assert.equal(grouped[0].files.high, "inbox/Ballad/Sau Cơn Mưa - An Nhiên [320].mp3");
  assert.equal(grouped[0].files.lossless, "inbox/Ballad/Sau Cơn Mưa - An Nhiên.flac");
  assert.equal(grouped[0].primaryPath, "inbox/Ballad/Sau Cơn Mưa - An Nhiên [320].mp3");

  assert.equal(grouped[1].cleanBasename, "Bài Khác - Ca Sĩ B");
  assert.equal(grouped[1].files.untyped, "inbox/V-Pop/Bài Khác - Ca Sĩ B.mp3");

  assert.equal(grouped[2].files.normal, "inbox/V-Pop/Bài Thiếu Hậu Tố - Ca Sĩ C [128].mp3");
  assert.equal(grouped[2].files.high, null);
  assert.deepEqual(findUntypedAudioFiles(grouped), [
    "inbox/V-Pop/Bài Khác - Ca Sĩ B.mp3",
    "inbox/V-Pop/Bài Thiếu Hậu Tố - Ca Sĩ C.mp3"
  ]);
});

test("buildSongDoc preserves 3 distinct audioUrls and optional replayGainDb", () => {
  const doc = buildSongDoc(
    {
      title: "Nàng Thơ",
      artistName: "Hoàng Dũng",
      audioUrls: {
        normal: "https://cdn/128.mp3",
        high: "https://cdn/320.mp3",
        lossless: "https://cdn/lossless.flac"
      },
      replayGainDb: -4.25
    },
    __dirname,
    5000
  );

  assert.equal(doc.data.audioUrl, "https://cdn/320.mp3");
  assert.equal(doc.data.audioUrls.normal, "https://cdn/128.mp3");
  assert.equal(doc.data.audioUrls.high, "https://cdn/320.mp3");
  assert.equal(doc.data.audioUrls.lossless, "https://cdn/lossless.flac");
  assert.equal(doc.data.replayGainDb, -4.25);

  const twoQualityDoc = buildSongDoc(
    {
      title: "Nơi Này Có Anh",
      artistName: "Sơn Tùng M-TP",
      audioUrls: {
        normal: "https://cdn/128.mp3",
        high: "https://cdn/320.mp3"
      }
    },
    __dirname,
    6000
  );
  assert.equal(twoQualityDoc.data.audioUrls.normal, "https://cdn/128.mp3");
  assert.equal(twoQualityDoc.data.audioUrls.high, "https://cdn/320.mp3");
  assert.equal(twoQualityDoc.data.audioUrls.lossless, "");
});

function createMockDb(users = [], existingLogs = new Set()) {
  const removedTokenUpdates = [];
  const logs = new Set(existingLogs);

  function matchWhere(user, field, values) {
    const arr = Array.isArray(user[field]) ? user[field] : [];
    return values.some((val) => arr.includes(val));
  }

  return {
    removedTokenUpdates,
    logs,
    collection(name) {
      if (name === "users") {
        return {
          where(field, _op, values) {
            return {
              async get() {
                const docs = users
                  .filter((u) => matchWhere(u, field, values))
                  .map((u) => ({
                    id: u.uid,
                    data: () => u,
                    ref: {
                      async update(payload) {
                        removedTokenUpdates.push({ uid: u.uid, payload });
                      }
                    }
                  }));
                return { docs };
              }
            };
          }
        };
      }
      if (name === "notification_logs") {
        return {
          doc(key) {
            return { id: key };
          }
        };
      }
      throw new Error(`Unexpected collection: ${name}`);
    },
    async runTransaction(fn) {
      const pendingWrites = [];
      const tx = {
        async get(ref) {
          return { exists: logs.has(ref.id) };
        },
        set(ref) {
          pendingWrites.push(ref.id);
        }
      };
      await fn(tx);
      pendingWrites.forEach((id) => logs.add(id));
    }
  };
}

test("extractSongNotificationInput & extractAlbumNotificationInput build expected PushNotificationParser payload", () => {
  const songInput = extractSongNotificationInput("song_test_1", {
    title: "Âm Thầm Bên Em",
    artistIds: ["art_mtp", "art_guest"],
    artistNames: ["Sơn Tùng M-TP", "Guest"],
    albumId: "alb_sky"
  });
  assert.equal(songInput.dedupKey, "new_song_song_test_1");
  assert.deepEqual(songInput.artistIds, ["art_mtp", "art_guest"]);
  assert.equal(songInput.payload.type, "new_song");
  assert.equal(songInput.payload.songId, "song_test_1");
  assert.equal(songInput.payload.albumId, "alb_sky");
  assert.equal(songInput.payload.artistId, "art_mtp");

  const albumInput = extractAlbumNotificationInput("alb_test_1", {
    title: "m-tp M-TP",
    artistId: "art_mtp",
    artistName: "Sơn Tùng M-TP"
  });
  assert.equal(albumInput.dedupKey, "new_album_alb_test_1");
  assert.deepEqual(albumInput.artistIds, ["art_mtp"]);
  assert.equal(albumInput.payload.type, "new_album");
  assert.equal(albumInput.payload.albumId, "alb_test_1");
});

test("notifyReleaseToFollowers deduplicates users across followingArtistIds/favoriteArtistIds, respects muted setting, and cleans invalid tokens", async () => {
  const users = [
    {
      uid: "u_follower",
      followingArtistIds: ["art_1"],
      favoriteArtistIds: ["art_1"],
      fcmTokens: ["tok_valid", "tok_stale"],
      notificationSettings: { newReleases: true }
    },
    {
      uid: "u_favorite_only",
      followingArtistIds: [],
      favoriteArtistIds: ["art_1"],
      fcmTokens: ["tok_fav"],
      notificationSettings: { newReleases: true }
    },
    {
      uid: "u_muted",
      followingArtistIds: ["art_1"],
      fcmTokens: ["tok_muted"],
      notificationSettings: { newReleases: false }
    },
    {
      uid: "u_duplicate_log",
      followingArtistIds: ["art_1"],
      fcmTokens: ["tok_dup"],
      notificationSettings: { newReleases: true }
    }
  ];
  const mockDb = createMockDb(users, new Set(["u_duplicate_log_new_song_song_1"]));
  const sentMessages = [];
  const mockMessaging = {
    async sendEachForMulticast(msg) {
      sentMessages.push(msg);
      if (msg.tokens.includes("tok_stale")) {
        return {
          successCount: 1,
          failureCount: 1,
          responses: [
            { success: true },
            { success: false, error: { code: "messaging/registration-token-not-registered" } }
          ]
        };
      }
      return {
        successCount: msg.tokens.length,
        failureCount: 0,
        responses: msg.tokens.map(() => ({ success: true }))
      };
    }
  };

  const songInput = extractSongNotificationInput("song_1", {
    title: "Bài Mới",
    artistIds: ["art_1"],
    artistNames: ["Ca Sĩ 1"]
  });
  const stats = await notifyReleaseToFollowers({
    db: mockDb,
    messaging: mockMessaging,
    artistIds: songInput.artistIds,
    payload: songInput.payload,
    dedupKey: songInput.dedupKey
  });

  assert.equal(stats.followersMatched, 4);
  assert.equal(stats.sent, 2);
  assert.equal(stats.failed, 1);
  assert.equal(stats.skippedMuted, 1);
  assert.equal(stats.skippedDuplicate, 1);
  assert.equal(sentMessages.length, 2);
  assert.equal(sentMessages[0].data.notificationId, "new_song_song_1");
  assert.equal(sentMessages[0].android.notification.channelId, "grandsoniq_music_releases");
  assert.equal(mockDb.removedTokenUpdates.length, 1);
  assert.equal(mockDb.removedTokenUpdates[0].uid, "u_follower");
});

test("handleNotifyReleaseHttpRequest enforces secret auth and validates method", async () => {
  const createRes = () => {
    const out = { statusCode: 200, body: null };
    return {
      out,
      status(code) {
        out.statusCode = code;
        return this;
      },
      json(data) {
        out.body = data;
        return out;
      }
    };
  };

  const getRes = createRes();
  await handleNotifyReleaseHttpRequest(
    { method: "GET", headers: {} },
    getRes,
    { db: createMockDb(), secret: "topsecret" }
  );
  assert.equal(getRes.out.statusCode, 405);

  const unauthRes = createRes();
  await handleNotifyReleaseHttpRequest(
    { method: "POST", headers: { authorization: "Bearer wrong" }, body: {} },
    unauthRes,
    { db: createMockDb(), secret: "topsecret" }
  );
  assert.equal(unauthRes.out.statusCode, 401);

  const okRes = createRes();
  await handleNotifyReleaseHttpRequest(
    { method: "POST", headers: { authorization: "Bearer topsecret" }, body: { songId: "missing" } },
    okRes,
    {
      db: {
        collection() {
          return {
            doc() {
              return { async get() { return { exists: false }; } };
            }
          };
        }
      },
      secret: "topsecret"
    }
  );
  assert.equal(okRes.out.statusCode, 400);
});
