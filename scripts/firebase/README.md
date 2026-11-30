# Công cụ nạp & đồng bộ dữ liệu nhạc GrandSoniq

Thư mục này chứa 2 script chính cho nhóm:

1. **`auto-upload.js`:** Thả file `.mp3` (+ ảnh `.jpg`/`.png`/`.webp` và lời `.lrc` nếu có) vào `inbox/` rồi chạy `node auto-upload.js` -> tự đọc ID3 tag & `duration`, tự tìm bù ảnh/lời karaoke, tự upload lên Cloudinary, đẩy thẳng lên Firestore và đồng bộ vào `data.json` & `lyrics/`.
2. **`seed.js`:** Nạp toàn bộ dữ liệu trong `data.json` + lời `.lrc` trong `lyrics/` lên Firebase Firestore (không cần Cloudinary key).

---

## 1. Cài đặt lần đầu

```powershell
cd scripts\firebase
npm install
```

1. **Firebase Admin SDK Key:** Đặt file `serviceAccountKey.json` (hoặc file `*firebase-adminsdk*.json`) vào thư mục `scripts/firebase/`.
2. **Cloudinary Key (chỉ cần khi dùng `auto-upload.js`):** Copy `.env.example` thành `.env` và điền 3 biến:
   - `CLOUDINARY_CLOUD_NAME`
   - `CLOUDINARY_API_KEY`
   - `CLOUDINARY_API_SECRET`

---

## 2. Cách 1: Tự động hóa hoàn toàn với `auto-upload.js`

### 2.1. Quy ước đặt tên trong `scripts/firebase/inbox/`

Dùng dấu **` - ` (có khoảng trắng hai bên)** giữa tên bài và tên nghệ sĩ để script tách metadata chính xác:

```text
scripts/firebase/inbox/
├── Ballad/                                   <-- Tên thư mục con = Thể loại (genre)
│   ├── Sau Cơn Mưa - An Nhiên.mp3            <-- Bắt buộc: <Tên Bài> - <Nghệ Sĩ>.mp3
│   ├── Sau Cơn Mưa - An Nhiên.jpg            <-- (Tùy chọn) Ảnh bìa trùng tên gốc
│   └── Sau Cơn Mưa - An Nhiên.lrc            <-- (Tùy chọn) Lời karaoke trùng tên gốc
├── V-Pop/
│   └── Bài Hát Mới - Ca Sĩ A.mp3             <-- Chỉ cần .mp3, script tự tìm bù ảnh & lời
├── _albums/                                  <-- (Tùy chọn) Ảnh bìa Album
│   └── Album - Tên Album - Nghệ Sĩ.jpg
├── _artists/                                 <-- (Tùy chọn) Avatar (1:1) & Cover (16:9) Nghệ sĩ
│   ├── Artist - Nghệ Sĩ - avatar.jpg
│   └── Artist - Nghệ Sĩ - cover.jpg
└── _playlists/                               <-- (Tùy chọn) Ảnh bìa Playlist
    └── Playlist - Top V-Pop Nổi Bật.jpg
```

**Thứ tự tự động xử lý:**
- **Thời lượng (`duration`) & Tag:** Tự đọc từ `.mp3` qua `music-metadata` (nếu thiếu tag thì tách từ `<Tên Bài> - <Nghệ Sĩ>`).
- **Ảnh bìa bài hát:** Ảnh trùng tên trong `inbox/` -> Ảnh nhúng trong `.mp3` -> Apple iTunes Search -> Ảnh dự phòng trong `scripts/firebase/default-covers/` (nếu bạn tự thêm).
- **Lời karaoke (`.lrc`):** File `.lrc` trùng tên trong `inbox/` -> Tự tra cứu từ LRCLIB -> Rỗng nếu chưa có.

### 2.2. Lệnh chạy `auto-upload.js`

```powershell
cd scripts\firebase

npm run upload:dry            # Hoặc: node auto-upload.js --dry-run (kiểm tra file, chưa upload)
npm run upload                # Hoặc: node auto-upload.js (upload Cloudinary + Firestore + cập nhật data.json)
```

**Cờ (flag) bổ sung:**
- `--dry-run`: Xem trước danh sách bài/tài nguyên sẽ xử lý mà không upload hay ghi Firestore.
- `--keep`: Giữ nguyên file trong `inbox/` thay vì chuyển sang `uploaded/`.
- `--no-sync-data`: Chỉ đẩy lên Cloudinary/Firestore, không ghi lại vào `data.json` và `lyrics/`.

---

## 3. Cách 2: Tự điền `data.json` + `lyrics/*.lrc` và chạy `seed.js`

Dùng khi bạn đã có sẵn URL `.mp3`/ảnh trên Cloudinary (hoặc CDN khác) và muốn đồng bộ lên Firestore:

1. Mở `scripts/firebase/data.json` và điền vào `genres`, `artists`, `albums`, `songs`, `playlists`.
2. Nếu có lời karaoke, tạo file `scripts/firebase/lyrics/<song_id>.lrc` và trỏ `"lyricsFile": "lyrics/<song_id>.lrc"` trong item bài hát (hoặc điền chuỗi trực tiếp vào `"lyrics"`).
3. Kiểm tra khớp ID giữa các collection:
   - `songs[].artistId` khớp `artists[].id`
   - `songs[].albumId` khớp `albums[].id` (và `albums[].songIds` chứa `song.id`)
   - `songs[].genreId` khớp `genres[].id`
   - `songs[].duration` tính bằng **mili-giây** (VD 3 phút 30 giây = `210000`)
   - `playlists[].isPublic = true` để playlist hiển thị trên Trang chủ & Tìm kiếm
4. Chạy seed:

```powershell
cd scripts\firebase

npm run seed:dry              # Hoặc: node seed.js --dry-run (kiểm tra trước số document)
npm run seed                  # Hoặc: node seed.js (đẩy toàn bộ lên Firestore)
```

---

## 4. Kiểm tra script & Quy tắc Git

```powershell
npm test                      # Chạy unit test cho lib/helpers.js
```

- **Nên commit:** `data.json`, `lyrics/*.lrc`, code script (`seed.js`, `auto-upload.js`, `lib/`, `test/`, `package.json`, `README.md`).
- **Không commit (đã được `.gitignore` chặn):** `.env`, `serviceAccountKey.json`, `*firebase-adminsdk*.json`, `inbox/`, `uploaded/`, `node_modules/`, `app/google-services.json`.
