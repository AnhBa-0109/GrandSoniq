const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const {
  slugify,
  normalizeGenre,
  parseSongFilename,
  parseSidecarAssetName,
  buildSongDoc,
  buildArtistDoc,
  buildAlbumDoc,
  buildPlaylistDoc
} = require("../lib/helpers");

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
    assert.equal(song.data.audioUrls.normal, "https://cdn/test.mp3");
    assert.match(song.data.lyrics, /\[00:05\.00\]Câu hát mở đầu/);

    const playlist = buildPlaylistDoc({ name: "Top V-Pop Nổi Bật" }, 3000);
    assert.equal(playlist.id, "pl_top_v_pop_noi_bat");
    assert.equal(playlist.data.isPublic, true);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});
