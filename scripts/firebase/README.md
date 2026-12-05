# Công cụ nạp & đồng bộ dữ liệu nhạc GrandSoniq

Thư mục này chứa bộ script Node.js giúp nhóm đưa nhạc lên **Cloudinary + Firebase Firestore** và quản lý quan hệ nhiều-nhiều (`songs <-> artists`, `songs <-> playlists`) đồng bộ với app Android:

1. **`auto-upload.js`:** Thả file audio (`.mp3`, `.flac`, `.wav`, `.m4a`, `.ogg`, hỗ trợ **đủ 3 chất lượng `normal`/`high`/`lossless`** tự động hoặc gán hậu tố) (+ ảnh `.jpg`/`.png`/`.webp`, lời `.lrc`, danh sách `_playlists/*.txt` nếu có) vào `inbox/` rồi chạy `node auto-upload.js` -> tự đọc ID3 tag, `duration` & `replayGainDb`, tự tách nhiều nghệ sĩ (`artistIds`, `artistNames`), tìm bù ảnh/lời karaoke, upload đủ 3 mức chất lượng lên Cloudinary, đẩy thẳng lên Firestore (`audioUrl` + `audioUrls.{normal,high,lossless}`, đồng bộ 2 chiều `playlists.songIds <-> songs.playlistIds`) và ghi bản sao lưu cục bộ vào `data.json` & `lyrics/`.
2. **`seed.js`:** Nạp toàn bộ dữ liệu trong `data.json` + lời `.lrc` trong `lyrics/` lên Firestore (không cần Cloudinary key), tự chuẩn hóa schema `artistIds`/`artistNames` và đồng bộ 2 chiều `playlistIds <-> songIds`.
3. **`link_song_relations.js`:** Gắn nhanh nhiều nghệ sĩ hoặc nhiều playlist cho một bài hát đã có sẵn trên Firestore (`set-artists`, `add-artists`, `add-playlists`).
4. **`migrate_many_to_many.js`:** Chuẩn hóa dữ liệu Firestore cũ (`artistId` -> `artistIds`/`artistNames` và đồng bộ 2 chiều `songs.playlistIds <-> playlists.songIds`).

---

## 1. Cài đặt lần đầu

```powershell
cd scripts\firebase
npm install
```

1. **Firebase Admin SDK Key:** Đặt file `serviceAccountKey.json` (hoặc file `*firebase-adminsdk*.json`) vào thư mục `scripts/firebase/`.
2. **Cloudinary Key (chỉ cần khi `auto-upload.js` có file `.mp3` hoặc ảnh cần upload):** Copy `.env.example` thành `.env` và điền 3 biến:
   - `CLOUDINARY_CLOUD_NAME`
   - `CLOUDINARY_API_KEY`
   - `CLOUDINARY_API_SECRET`

---

## 2. Cách 1: Tự động hóa hoàn toàn với `auto-upload.js`

### 2.1. Quy ước đặt tên trong `scripts/firebase/inbox/`

Dùng dấu **` - ` (có khoảng trắng hai bên)** giữa tên bài và phần nghệ sĩ. Nếu bài hát có nhiều nghệ sĩ hợp tác, dùng `,`, `;`, `&`, `feat.`, `ft.`, hoặc ` x ` (VD: `Ca Sĩ A, Ca Sĩ B` hoặc `Ca Sĩ A feat. Ca Sĩ B`; nghệ sĩ có dấu gạch nối như `Jack - J97` vẫn được giữ nguyên thành 1 nghệ sĩ):

```text
scripts/firebase/inbox/
├── Ballad/                                   <-- Tên thư mục con = Thể loại (genre)
│   ├── Sau Cơn Mưa - An Nhiên.mp3            <-- Bắt buộc: <Tên Bài> - <Nghệ Sĩ>.mp3
│   ├── Sau Cơn Mưa - An Nhiên.jpg            <-- (Tùy chọn) Ảnh bìa trùng tên gốc
│   └── Sau Cơn Mưa - An Nhiên.lrc            <-- (Tùy chọn) Lời karaoke trùng tên gốc
├── Rap/
│   └── Bài Kết Hợp - Nghệ Sĩ A, Nghệ Sĩ B.mp3 <-- Tự tách artistIds/artistNames & tạo đủ 2 hồ sơ artists
├── _albums/                                  <-- (Tùy chọn) Ảnh bìa Album
│   └── Album - Tên Album - Nghệ Sĩ.jpg
├── _artists/                                 <-- (Tùy chọn) Avatar (1:1) & Cover (16:9) cho từng Nghệ sĩ
│   ├── Artist - Nghệ Sĩ A - avatar.jpg
│   ├── Artist - Nghệ Sĩ A - cover.jpg
│   └── Artist - Nghệ Sĩ B - avatar.jpg
└── _playlists/                               <-- (Tùy chọn) Ảnh bìa & danh sách bài Playlist
    ├── Playlist - Top V-Pop Nổi Bật.jpg
    └── Playlist - Top V-Pop Nổi Bật.txt      <-- (Tùy chọn) Liệt kê bài hoặc luật @genre:/@artist:
```

**Tự động phân bài & đồng bộ 2 chiều Playlist (`_playlists/*.txt` hoặc `.m3u`):**
- Mỗi dòng trong `Playlist - <Tên Playlist>.txt` có thể ghi:
  - `<Tên Bài> - <Nghệ Sĩ>` (hoặc `<Tên Bài> - <Một Nghệ Sĩ Tham Gia>`)
  - `<Tên Bài>`
  - `song_id` (VD `song_sau_con_mua_an_nhien`)
  - Hoặc quy tắc: `@genre: <thể loại>`, `@artist: <nghệ sĩ>`, `@all`, `@description: ...`, `@category: ...` (dòng bắt đầu bằng `#` là ghi chú).
- Khi chạy thật (không phải `--dry-run`), script tự đọc thêm danh mục bài hát đã có sẵn trên Firestore (`songs`) gộp với bài mới trong `inbox/` và `data.json`, sau đó **đồng bộ 2 chiều**:
  - Thêm vào `playlists/{plId}.songIds`
  - Thêm ngược `plId` vào `songs/{songId}.playlistIds`
- Khi không kèm ảnh bìa hay file `.mp3`, bước tạo/cập nhật playlist bằng `.txt` **không cần Cloudinary `.env`**.

**Quy tắc upload 1 / 2 / 3 chất lượng (`normal` 128k / `high` 320k / `lossless` FLAC):**
- **Mặc định (Giữ đúng chất lượng thực tế bạn thả vào `inbox/`):** Bạn thả bao nhiêu bản chất lượng cho 1 bài hát, script upload **đúng bấy nhiêu bản** vào `audioUrls` (không tự tạo bản `lossless` giả từ `.mp3`):
  - **Đủ 3 chất lượng:** Thả cả 3 file `[128].mp3`, `[320].mp3`, `.flac` (cùng tên gốc) → tự gom thành 1 bài và lưu đủ 3 link `audioUrls.{normal,high,lossless}`.
  - **Chỉ có 2 chất lượng (`128k` + `320k`):** Chỉ thả `[128].mp3` và `[320].mp3` → lưu đúng `normal` + `high`, để `lossless: ""`.
  - **Chỉ có 1 chất lượng:** Chỉ thả 1 file (VD `Nàng Thơ - Hoàng Dũng.mp3`) → lưu đúng 1 link `high` (hoặc `lossless` nếu là `.flac`).
- **Hậu tố tên file chất lượng (để script tự gom chung 1 bài và chung 1 ảnh `.jpg` / lời `.lrc`):**
  - `normal` (`128k`): `[128]`, `[128k]`, `[normal]`, `(128k)`, `_128`, `- normal` (VD `Sau Cơn Mưa - An Nhiên [128].mp3`)
  - `high` (`320k`): `[320]`, `[320k]`, `[high]`, `(320k)`, `_320`, `- high` (VD `Sau Cơn Mưa - An Nhiên [320].mp3`)
  - `lossless`: `[lossless]`, `[flac]`, `(lossless)`, `_lossless` **hoặc đuôi `.flac` / `.wav`** (VD `Sau Cơn Mưa - An Nhiên.flac`)

**Thứ tự tự động xử lý bài hát:**
- **Thời lượng (`duration`) & Tag:** Tự đọc từ `.mp3` qua `music-metadata`, tự làm sạch tiêu đề bị lặp tên nghệ sĩ / thiếu dấu nếu tên file đầy đủ hơn, và tách nhiều nghệ sĩ từ tên file nếu tag `.mp3` ghi thiếu.
- **Album (`albumId`):** Mặc định khi bạn thả bài vào `inbox/<Thể loại>/` (dù để upload lẻ không thuộc album/playlist nào hay đi cùng `_playlists/`), script **không tự tạo album giả** (`albumId = ""`) và tự loại bỏ tag rác như `NhacCuaTui.com`. Album chỉ được tạo/gắn khi bạn đặt bài vào `inbox/_albums/<Tên Album>/`, có ảnh `Album - <Tên Album> - <Nghệ Sĩ>.*`, hoặc chạy kèm cờ `--with-albums`.
- **Ảnh bìa bài hát:** Ảnh trùng tên trong `inbox/` -> Ảnh nhúng trong `.mp3` -> Apple iTunes Search -> Ảnh dự phòng trong `scripts/firebase/default-covers/` (nếu bạn tự thêm).
- **Lời karaoke (`.lrc`):** File `.lrc` trùng tên trong `inbox/` -> Tự tra cứu từ LRCLIB -> Rỗng nếu chưa có.

### 2.2. Lệnh chạy `auto-upload.js`

```powershell
cd scripts\firebase

npm run upload:dry            # Hoặc: node auto-upload.js --dry-run (kiểm tra file, chưa upload)
npm run upload                # Hoặc: node auto-upload.js (Cloudinary + Firestore + sao lưu data.json)
```

**Cờ (flag) bổ sung:**
- `--dry-run`: Xem trước danh sách bài/nghệ sĩ/playlist sẽ xử lý mà không upload hay ghi Firestore.
- `--with-albums`: Cho phép dùng tag `album` hợp lệ trong file `.mp3` để tự tạo album ngay cả khi không để trong `_albums/`.
- `--no-album`: Bỏ qua mọi gắn kết album (`albumId = ""`).
- `--keep`: Giữ nguyên file trong `inbox/` thay vì chuyển sang `uploaded/`.
- `--no-sync-data`: Chỉ đẩy trực tiếp lên Cloudinary & Firestore, **không ghi** lại vào `data.json` và `lyrics/` (dùng khi không cần giữ bản sao lưu JSON cục bộ).
- `--auto-qualities` / `--transcode`: Tự động chuyển đổi/bổ sung các chất lượng còn thiếu từ file nguồn (qua `ffmpeg` local hoặc Cloudinary `eager` transformations).
- `--single-url`: Chỉ upload 1 bản duy nhất (nếu thả 1 file chưa gắn tag chất lượng).
- `--no-lossless`: Bỏ qua không upload/tạo bản `lossless` (`FLAC`).
- `--no-ffmpeg` / `--cloudinary-eager`: Khi chạy kèm `--auto-qualities`, ép dùng Cloudinary `eager` thay vì `ffmpeg` local.

*(Biến môi trường tùy chọn `FFMPEG_PATH` trong `.env` nếu `ffmpeg` không nằm trong `PATH` hệ thống.)*

---

## 3. Cách 2: Tự điền `data.json` + `lyrics/*.lrc` và chạy `seed.js`

Dùng khi bạn đã có sẵn URL `.mp3`/ảnh trên Cloudinary (hoặc muốn nạp lại toàn bộ dữ liệu từ bản sao lưu JSON lên một Firestore DB khác):

1. Mở `scripts/firebase/data.json` và điền vào `genres`, `artists`, `albums`, `songs`, `playlists`.
2. Nếu có lời karaoke, tạo file `scripts/firebase/lyrics/<song_id>.lrc` và trỏ `"lyricsFile": "lyrics/<song_id>.lrc"` trong item bài hát (hoặc điền chuỗi trực tiếp vào `"lyrics"`).
3. Kiểm tra khớp trường & ID theo schema nhiều-nhiều hiện tại của app:
   - `songs[].artistIds` (mảng ID nghệ sĩ, VD `["art_a", "art_b"]`) & `songs[].artistNames` (mảng tên, VD `["A", "B"]`) & `songs[].artistName` (`"A, B"`) khớp với `artists[].id` *(nếu JSON cũ còn dùng `artistId` đơn lẻ, `seed.js` vẫn tự chuyển đổi sang `artistIds`/`artistNames` khi chạy)*.
   - `songs[].albumId` khớp `albums[].id` (`albums[].artistId` khớp nghệ sĩ chính đầu tiên, `albums[].songIds` chứa `song.id`).
   - `songs[].playlistIds` và `playlists[].songIds` sẽ được `seed.js` tự động đồng bộ 2 chiều với nhau trước khi ghi Firestore.
   - `songs[].genreId` khớp `genres[].id`.
   - `songs[].duration` tính bằng **mili-giây** (VD 3 phút 30 giây = `210000`).
   - `playlists[].isPublic = true` để playlist hiển thị trên Trang chủ & Tìm kiếm.
4. Chạy seed:

```powershell
cd scripts\firebase

npm run seed:dry              # Hoặc: node seed.js --dry-run (kiểm tra trước số document)
npm run seed                  # Hoặc: node seed.js (đẩy toàn bộ lên Firestore)
```

---

## 4. Liên kết nhanh & Migration quan hệ nhiều-nhiều trên Firestore

Dùng cho dữ liệu **đã có sẵn trên Firestore**:

```powershell
cd scripts\firebase

# 1. Kiểm tra trước & chuẩn hóa dữ liệu cũ trên Firestore sang artistIds / artistNames / playlistIds
node migrate_many_to_many.js --dry-run
node migrate_many_to_many.js

# 2. Gán lại hoặc thêm nghệ sĩ kết hợp cho 1 bài hát đang có
node link_song_relations.js set-artists <songId> <artistId1>,<artistId2>
node link_song_relations.js add-artists <songId> <artistId2>

# 3. Gán bài hát vào nhiều playlist (đồng bộ 2 chiều playlists.songIds <-> songs.playlistIds)
node link_song_relations.js add-playlists <songId> <playlistId1>,<playlistId2>
```

---

## 5. Kiểm tra script & Quy tắc Git

```powershell
npm test                      # Chạy unit test cho lib/helpers.js
```

- **Code nên commit:** `seed.js`, `auto-upload.js`, `link_song_relations.js`, `migrate_many_to_many.js`, `lib/`, `test/`, `package.json`, `README.md` *(chỉ commit `data.json` và `lyrics/*.lrc` khi cả nhóm thống nhất dùng chung bộ JSON mẫu)*.
- **Không commit (đã được `.gitignore` chặn):** `.env`, `serviceAccountKey.json`, `*firebase-adminsdk*.json`, `inbox/`, `uploaded/`, `node_modules/`, `app/google-services.json`.
