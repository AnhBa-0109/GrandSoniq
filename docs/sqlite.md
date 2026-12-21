# Phụ lục SQLite trên Android

[Mục lục](README.md) · [32 bảng Cloud](schema.md)

Android Room sử dụng `grandsoniq_local.db` phiên bản 3. Sáu bảng dưới đây lưu dữ liệu cục bộ và bộ nhớ đệm. Không đẩy `localId` từ `local_device_songs` lên Firestore.

## R1 downloaded_songs

Lưu bài hát đã tải xuống máy nghe offline

**Khóa** — PK: songId

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `songId` | `TEXT` | PK | NOT NULL | Tham chiếu logic SONGS(id) | ID bài hát tải offline |
| 2 | `title` | `TEXT` |  | NOT NULL | - | Tên bài hát snapshot |
| 3 | `artistName` | `TEXT` |  | NOT NULL | - | Tên nghệ sĩ hiển thị offline |
| 4 | `localAudioPath` | `TEXT` |  | NOT NULL | File nội bộ tồn tại | Đường dẫn tệp âm thanh trên máy |
| 5 | `localCoverPath` | `TEXT` |  | NULL | - | Đường dẫn ảnh bìa trên máy |
| 6 | `fileSizeBytes` | `INTEGER` |  | NOT NULL | &gt;= 0 | Dung lượng tệp (bytes) |
| 7 | `downloadedAt` | `INTEGER` |  | NOT NULL | Epoch ms | Thời điểm tải xuống |

## R2 local_device_songs

Quét nhạc MP3/FLAC có sẵn trên bộ nhớ điện thoại (MediaStore)

**Khóa** — PK: localId

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `localId` | `TEXT` | PK | NOT NULL | local_&lt;mediaStoreId&gt; | ID cục bộ (KHÔNG đẩy lên Cloud recentSongIds) |
| 2 | `title` | `TEXT` |  | NOT NULL | - | Tên tệp / tag bài hát |
| 3 | `artistName` | `TEXT` |  | NOT NULL | - | Nghệ sĩ từ ID3 tag |
| 4 | `filePath` | `TEXT` |  | NOT NULL | URI MediaStore | Đường dẫn phát cục bộ |
| 5 | `durationMs` | `INTEGER` |  | NOT NULL | &gt;= 0 | Thời lượng (ms) |
| 6 | `scannedAt` | `INTEGER` |  | NOT NULL | Epoch ms | Thời điểm quét MediaStore gần nhất |

## R3 playback_cache

Khôi phục hàng đợi và vị trí phát gần nhất khi mở lại app

**Khóa** — PK: id (cố định 1)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `INTEGER` | PK | NOT NULL | = 1 | Bản ghi đơn lưu trạng thái phát |
| 2 | `lastSongId` | `TEXT` |  | NULL | - | ID bài đang phát dở |
| 3 | `lastPositionMs` | `INTEGER` |  | NOT NULL | &gt;= 0 | Vị trí phát dở (ms) |
| 4 | `queueJson` | `TEXT` |  | NOT NULL | JSON array | Danh sách hàng đợi cục bộ |
| 5 | `updatedAt` | `INTEGER` |  | NOT NULL | Epoch ms | Thời điểm lưu |

## R4 player_preferences

Lưu cấu hình DSP Equalizer, Crossfade và trình phát cục bộ

**Khóa** — PK: id (cố định 1)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `INTEGER` | PK | NOT NULL | = 1 | Bản ghi đơn cấu hình trình phát |
| 2 | `eqPreset` | `TEXT` |  | NOT NULL | Normal / Bass / Pop... | Tên preset Equalizer đang chọn |
| 3 | `eqBandsJson` | `TEXT` |  | NOT NULL | JSON 5 dải tần | Mức khuếch đại các dải EQ |
| 4 | `crossfadeSeconds` | `INTEGER` |  | NOT NULL | 0..12 | Số giây chuyển tiếp mượt giữa 2 bài |
| 5 | `sleepTimerEndMs` | `INTEGER` |  | NOT NULL | &gt;= 0 | Mốc tắt nhạc hẹn giờ |
| 6 | `repeatMode` | `TEXT` |  | NOT NULL | OFF \| ONE \| ALL | Chế độ lặp lại |
| 7 | `isShuffle` | `INTEGER` |  | NOT NULL | 0 \| 1 | Trạng thái phát ngẫu nhiên |
| 8 | `autoplayEnabled` | `INTEGER` |  | NOT NULL | 0 \| 1 | Tự động gợi ý phát tiếp |
| 9 | `gaplessEnabled` | `INTEGER` |  | NOT NULL | 0 \| 1 | Phát nối tiếp không khoảng lặng |
| 10 | `replayGainEnabled` | `INTEGER` |  | NOT NULL | 0 \| 1 | Cân bằng âm lượng ReplayGain |
| 11 | `equalizerEnabled` | `INTEGER` |  | NOT NULL | 0 \| 1 | Bật/tắt bộ cân bằng âm thanh |

## R5 cached_feed

Bộ nhớ đệm màn hình Home giảm tải đọc Firestore khi mất mạng

**Khóa** — PK: sectionKey

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `sectionKey` | `TEXT` | PK | NOT NULL | trending / new_releases... | Mã phân vùng trang Home |
| 2 | `payloadJson` | `TEXT` |  | NOT NULL | JSON snapshot | Dữ liệu danh sách bài/album đã cache |
| 3 | `updatedAt` | `INTEGER` |  | NOT NULL | Epoch ms | Thời điểm làm mới cache |

## R6 recognition_history

Lịch sử nhận diện bài hát từ micro (Music Recognition)

**Khóa** — PK: id (Auto)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `INTEGER` | PK | NOT NULL | AUTO INCREMENT | Khóa tự tăng cục bộ |
| 2 | `songId` | `TEXT` |  | NULL | - | ID bài hát khớp được trên Cloud (nếu có) |
| 3 | `title` | `TEXT` |  | NOT NULL | - | Tên bài nhận diện được |
| 4 | `artistName` | `TEXT` |  | NOT NULL | - | Tên nghệ sĩ |
| 5 | `coverUrl` | `TEXT` |  | NULL | - | Ảnh bìa kết quả |
| 6 | `audioUrl` | `TEXT` |  | NULL | - | URL nghe thử/phát lại |
| 7 | `matchSource` | `TEXT` |  | NOT NULL | audd \| local_catalog | Nguồn thuật toán khớp nhạc |
| 8 | `confidence` | `REAL` |  | NOT NULL | 0.0..1.0 | Độ tin cậy nhận diện |
| 9 | `recognizedAt` | `INTEGER` |  | NOT NULL | Epoch ms | Thời điểm nhận diện |
