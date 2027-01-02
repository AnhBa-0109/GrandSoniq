# Đặc tả 32 bảng Cloud

[Mục lục](README.md) · [Ràng buộc toàn vẹn](constraints.md) · [SQLite](sqlite.md)

**PK** là khóa chính, **FK** là khóa ngoại. Mỗi bảng liệt kê kiểu logic, khả năng nhận giá trị NULL, miền giá trị và mô tả nghiệp vụ của từng thuộc tính.

## Nhóm A — Tài khoản, Phân quyền, Thiết bị, Xác thực OTP & Đơn vị sở hữu (Bảng 01–07)

### 01 USERS

Hồ sơ & Trạng thái tài khoản người dùng

Lưu thông tin định danh cốt lõi; các mảng yêu thích, nghe gần đây và theo dõi được tách sang các bảng liên kết Nhóm C

**Khóa** — PK: uid

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `uid` | `VARCHAR(128)` | PK | NOT NULL | Firebase Auth UID | Mã định danh duy nhất người dùng |
| 2 | `display_name` | `VARCHAR(100)` |  | NOT NULL | Độ dài 2..100 | Tên hiển thị công khai |
| 3 | `email` | `VARCHAR(255)` |  | NOT NULL | UNIQUE, chuẩn email | Địa chỉ email đăng nhập / liên hệ |
| 4 | `email_verified` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Cờ đã xác thực OTP email hay chưa |
| 5 | `email_verified_at` | `TIMESTAMP` |  | NULL | &gt;= created_at | Thời điểm xác thực email thành công |
| 6 | `avatar_url` | `TEXT` |  | NULL | URL hợp lệ | Ảnh đại diện người dùng |
| 7 | `gender` | `VARCHAR(20)` |  | NOT NULL | male \| female \| other \| unspecified | Giới tính phục vụ cá nhân hóa |
| 8 | `birth_date` | `DATE` |  | NULL | &lt;= CURRENT_DATE | Ngày sinh phục vụ thống kê &amp; gợi ý |
| 9 | `onboarding_status` | `VARCHAR(20)` |  | NOT NULL | pending \| completed | Trạng thái hoàn tất chọn sở thích ban đầu |
| 10 | `listening_tier` | `VARCHAR(20)` | FK | NOT NULL | FK -&gt; TIER_POLICIES(tier_code) | Gói hiện hành (free / premium) |
| 11 | `premium_activated_at` | `TIMESTAMP` |  | NULL | NULL nếu free | Thời điểm kích hoạt gói Premium |
| 12 | `premium_until` | `TIMESTAMP` |  | NULL | &gt; premium_activated_at | Thời điểm hết hạn gói Premium |
| 13 | `account_status` | `VARCHAR(20)` |  | NOT NULL | active \| locked | Trạng thái hoạt động của tài khoản |
| 14 | `lock_reason` | `TEXT` |  | NULL | Bắt buộc nếu locked | Lý do Admin khóa tài khoản |
| 15 | `locked_at` | `TIMESTAMP` |  | NULL | NULL nếu active | Thời điểm tài khoản bị khóa |
| 16 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm khởi tạo tài khoản |

### 02 USER_ROLES

Phân quyền đa vai trò RBAC

Thay thế cơ chế gán quyền cứng đơn lẻ; cho phép một người dùng kiêm nhiều vai trò vận hành

**Khóa** — PK: (user_id, role_code)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng được cấp vai trò |
| 2 | `role_code` | `VARCHAR(20)` | PK | NOT NULL | admin \| editor \| publisher | Mã vai trò (listener mặc định ở USERS) |
| 3 | `granted_by` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Admin thực hiện cấp quyền |
| 4 | `granted_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm cấp vai trò |

### 03 USER_SETTINGS

Cài đặt phát nhạc & Thông báo cá nhân

Quan hệ 1-1 tùy chọn với USERS; tách khỏi USERS để giữ hồ sơ gọn nhẹ, không mang dữ liệu cấu hình UI

**Khóa** — PK / FK: user_id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Chủ sở hữu bộ cài đặt |
| 2 | `audio_quality` | `VARCHAR(20)` |  | NOT NULL | normal \| high \| lossless | Chất lượng phát nhạc mặc định |
| 3 | `wifi_only_download` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Chỉ cho tải nhạc offline khi dùng Wi-Fi |
| 4 | `data_saver` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Bật chế độ tiết kiệm dữ liệu di động |
| 5 | `notif_account_security` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Nhận cảnh báo bảo mật tài khoản |
| 6 | `notif_new_releases` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Nhận thông báo phát hành bài hát mới |
| 7 | `notif_premium_updates` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Nhận thông báo gia hạn/hết hạn Premium |
| 8 | `notif_system_announcements` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Nhận thông báo bảo trì/hệ thống chung |
| 9 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm cập nhật cài đặt gần nhất |
| 10 | `is_private_listening` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Nghe riêng tư, không chia sẻ bài đang phát |

Trạng thái bài đang phát của bạn bè lưu trong Firebase Realtime Database. Xem [trạng thái đang nghe](listening-presence.md) để cấu hình và triển khai.

### 04 USER_DEVICES

Thiết bị nhận Push Notification FCM

Mỗi thiết bị cài app đăng ký 1 FCM token riêng để hệ thống gửi Push Notification bài mới, Premium, bảo mật

**Khóa** — PK: device_id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `device_id` | `VARCHAR(128)` | PK | NOT NULL | UUID / Installation ID | Mã định danh thiết bị cài đặt app |
| 2 | `user_id` | `VARCHAR(128)` | FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng đang đăng nhập trên thiết bị |
| 3 | `fcm_token` | `TEXT` |  | NOT NULL | Firebase Cloud Messaging token | Mã đích để Cloud Functions bắn push |
| 4 | `platform` | `VARCHAR(16)` |  | NOT NULL | android \| ios \| web | Hệ điều hành thiết bị |
| 5 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Lần làm mới token gần nhất |

### 05 EMAIL_VERIFICATIONS

Phiên xác thực OTP Email — Theo bang6_7 & chuẩn snake_case

Mỗi tài khoản có tối đa 1 phiên OTP tại email_verifications/{uid}; xóa phiên OTP ngay khi xác minh thành công, chỉ backend Vercel truy cập

**Khóa** — PK / FK: user_id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | UID Firebase Auth của tài khoản có phiên OTP (lưu ở mã tài liệu {uid}) |
| 2 | `email` | `VARCHAR(255)` |  | NOT NULL | Chuẩn email | Địa chỉ nhận mã tại thời điểm phát; backend đối chiếu với email hiện tại khi xác thực |
| 3 | `code_hash` | `VARCHAR(128)` |  | NOT NULL | HMAC-SHA-256 | Giá trị HMAC-SHA-256 của mã OTP gắn với UID và email; mã gốc chỉ gửi qua email |
| 4 | `expires_at` | `TIMESTAMP` |  | NOT NULL | Server time + 10 phút | Hạn sử dụng 10 phút tính từ lúc SMTP chấp nhận thư và backend ghi nhận |
| 5 | `attempts` | `INT` |  | NOT NULL | 0..5, DEFAULT 0 | Số lần đã nhập sai mã hiện tại; sau 5 lần sai mã bị khóa |
| 6 | `delivery_pending` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Bắt đầu là true; chuyển thành false sau khi SMTP xong (đang true chưa thể xác thực) |

### 06 EMAIL_VERIFICATION_LIMITS

Giới hạn gửi OTP theo tài khoản — Theo bang6_7 & chuẩn snake_case

Lưu tại email_verification_limits/{uid} để giữ hạn mức trượt ngay cả khi phiên OTP bị thay thế/xóa; tối đa 5 lượt/60 phút, cách nhau >= 60s

**Khóa** — PK / FK: user_id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | UID Firebase Auth có hạn mức gửi (mã tài liệu {uid}) |
| 2 | `sent_at` | `ARRAY<INT64>` |  | NOT NULL | Unix ms (tối đa 5 mốc / 60 phút) | Danh sách mốc gửi tính bằng mili giây Unix; loại các mốc ngoài cửa sổ trong transaction |
| 3 | `pending` | `MAP` |  | NULL | Map tùy chọn (giữ chỗ SMTP) | Giữ chỗ lượt đang gửi; backend tạo trước khi gọi SMTP và xóa khi xử lý xong |
| 4 | `pending.id` | `VARCHAR(64)` |  | NULL | UUID (nếu pending != NULL) | Mã UUID giữ chỗ lượt gửi; khớp UUID này mới được ghi kết quả hoặc dọn phiên OTP |
| 5 | `pending.until` | `BIGINT` |  | NULL | Unix ms (+120 giây) | Mốc hết hạn giữ chỗ 120 giây để xử lý lại nếu tiến trình bị gián đoạn |

### 07 PUBLISHERS

Đơn vị nắm giữ bài hát / Đơn vị phát hành bản quyền

Thay thế ARTIST_MANAGERS để phản ánh đúng chủ thể nắm quyền phát hành bài hát/album (Hãng đĩa / Label / MCN), gồm logo nhận diện & tích xanh

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | pub_&lt;slug&gt; hoặc UUID | Mã định danh đơn vị sở hữu/phát hành |
| 2 | `name` | `VARCHAR(150)` |  | NOT NULL | UNIQUE | Tên hãng đĩa / đơn vị chủ quản bản quyền |
| 3 | `representative_uid` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Tài khoản người đại diện thực hiện đăng tải |
| 4 | `logo_url` | `TEXT` |  | NULL | URL hợp lệ | Logo đơn vị phát hành |
| 5 | `is_verified` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Dấu tích xanh hãng đĩa đã xác minh |
| 6 | `status` | `VARCHAR(20)` |  | NOT NULL | active \| suspended | Trạng thái hợp tác (suspended thì tạm khóa đăng) |
| 7 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm khởi tạo hồ sơ đơn vị |

## Nhóm B — Kho danh mục âm nhạc & Kiểm duyệt (Bảng 08–13)

### 08 GENRES

Thể loại âm nhạc

Danh mục chuẩn hóa thể loại; bài hát tham chiếu qua genre_id thay vì lưu chuỗi thô tự do

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | vpop, ballad, edm, rap... | Mã định danh thể loại viết thường |
| 2 | `name` | `VARCHAR(80)` |  | NOT NULL | UNIQUE | Tên thể loại hiển thị (V-Pop, Ballad...) |

### 09 ARTISTS

Nghệ sĩ biểu diễn

Thông tin nghệ sĩ dùng chung toàn hệ thống; tên nghệ sĩ không lưu trùng lặp trong SONGS

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | Slug hoặc UUID | Mã định danh nghệ sĩ |
| 2 | `name` | `VARCHAR(120)` |  | NOT NULL | Không rỗng | Nghệ danh chính thức |
| 3 | `bio` | `TEXT` |  | NULL | - | Tiểu sử nghệ sĩ |
| 4 | `avatar_url` | `TEXT` |  | NULL | URL hợp lệ | Ảnh đại diện nghệ sĩ |
| 5 | `cover_url` | `TEXT` |  | NULL | URL hợp lệ | Ảnh bìa trang nghệ sĩ |
| 6 | `is_verified` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Dấu tích xanh nghệ sĩ đã xác minh |
| 7 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm cập nhật gần nhất |

### 10 ALBUMS

Album phát hành & Đơn vị chủ quản

Gắn nghệ sĩ phát hành (artist_id), đơn vị nắm bản quyền (publisher_id) và luồng kiểm duyệt xuất bản

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | UUID / Slug | Mã định danh album |
| 2 | `title` | `VARCHAR(200)` |  | NOT NULL | Không rỗng | Tên album |
| 3 | `artist_id` | `VARCHAR(64)` | FK | NOT NULL | FK -&gt; ARTISTS(id) ON DELETE RESTRICT | Nghệ sĩ chính phát hành album |
| 4 | `publisher_id` | `VARCHAR(64)` | FK | NULL | FK -&gt; PUBLISHERS(id) ON DELETE RESTRICT | Đơn vị sở hữu / phát hành album |
| 5 | `cover_url` | `TEXT` |  | NULL | URL hợp lệ | Ảnh bìa album |
| 6 | `release_date` | `DATE` |  | NULL | - | Ngày phát hành chính thức |
| 7 | `moderation_status` | `VARCHAR(20)` |  | NOT NULL | pending \| approved \| rejected | Trạng thái kiểm duyệt nội dung |
| 8 | `submitted_by_uid` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Tài khoản thực hiện gửi đăng album |
| 9 | `reviewed_by` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Editor/Admin thực hiện duyệt |
| 10 | `reviewed_at` | `TIMESTAMP` |  | NULL | NULL nếu pending | Thời điểm duyệt album |
| 11 | `review_note` | `TEXT` |  | NULL | Bắt buộc nếu rejected | Ghi chú phản hồi khi từ chối |
| 12 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm tạo album |

### 11 SONGS

Bài hát trung tâm — Chuẩn 3NF

Loại bỏ các cột dư thừa (title_lowercase, mood, replay_gain_db); nối chặt thể loại, album, đơn vị bản quyền và người gửi/duyệt

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | UUID / Slug | Mã định danh bài hát |
| 2 | `title` | `VARCHAR(200)` |  | NOT NULL | Không rỗng | Tên bài hát |
| 3 | `genre_id` | `VARCHAR(64)` | FK | NOT NULL | FK -&gt; GENRES(id) ON DELETE RESTRICT | Thể loại chính của bài hát |
| 4 | `album_id` | `VARCHAR(64)` | FK | NULL | FK -&gt; ALBUMS(id) ON DELETE SET NULL | Album chứa bài hát (NULL nếu Single) |
| 5 | `track_number` | `INT` |  | NULL | &gt;= 1 hoặc NULL | Thứ tự bài trong album |
| 6 | `publisher_id` | `VARCHAR(64)` | FK | NULL | FK -&gt; PUBLISHERS(id) ON DELETE RESTRICT | Đơn vị nắm quyền phát hành bài hát |
| 7 | `cover_url` | `TEXT` |  | NULL | URL hợp lệ | Ảnh bìa bài hát |
| 8 | `duration_ms` | `INT` |  | NOT NULL | &gt; 0 | Thời lượng phát tính bằng mili-giây |
| 9 | `play_count` | `BIGINT` |  | NOT NULL | &gt;= 0, DEFAULT 0 | Tổng lượt phát toàn hệ thống |
| 10 | `lyrics` | `TEXT` |  | NULL | Hỗ trợ định dạng LRC | Lời bài hát đồng bộ timestamp |
| 11 | `is_premium` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Cờ bài hát độc quyền gói Premium |
| 12 | `moderation_status` | `VARCHAR(20)` |  | NOT NULL | pending \| approved \| rejected | Trạng thái kiểm duyệt nội dung |
| 13 | `submitted_by_uid` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Tài khoản nhân sự/đại diện gửi bài |
| 14 | `reviewed_by` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Editor/Admin duyệt phát hành |
| 15 | `reviewed_at` | `TIMESTAMP` |  | NULL | NULL nếu pending | Thời điểm hoàn tất duyệt |
| 16 | `review_note` | `TEXT` |  | NULL | Bắt buộc nếu rejected | Lý do từ chối nếu không đạt duyệt |
| 17 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm tạo bản ghi bài hát |

### 12 SONG_ARTISTS

Quan hệ Nhiều-Nhiều Bài hát & Nghệ sĩ — Đạt 1NF/3NF

Tách thuộc tính đa trị nghệ sĩ; mỗi bài có thể gồm nhiều nghệ sĩ chính/hát góp

**Khóa** — PK: (song_id, artist_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `song_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; SONGS(id) ON DELETE CASCADE | Bài hát tham gia biểu diễn |
| 2 | `artist_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; ARTISTS(id) ON DELETE RESTRICT | Nghệ sĩ tham gia |
| 3 | `artist_role` | `VARCHAR(20)` |  | NOT NULL | primary \| featured | Vai trò nghệ sĩ chính hoặc hát góp |

### 13 SONG_AUDIO_TIERS

Các mức chất lượng âm thanh — Đạt 1NF

Thay thế object audioUrls lồng nhiều chất lượng thành bảng phụ thuộc hoàn toàn vào (song_id, quality_tier)

**Khóa** — PK: (song_id, quality_tier)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `song_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; SONGS(id) ON DELETE CASCADE | Bài hát sở hữu file âm thanh |
| 2 | `quality_tier` | `VARCHAR(20)` | PK | NOT NULL | normal \| high \| lossless | Mức chất lượng chuẩn (128 / 320 / FLAC) |
| 3 | `audio_url` | `TEXT` |  | NOT NULL | URL hợp lệ | Đường dẫn stream tới Cloudinary / Storage |
| 4 | `bitrate_kbps` | `INT` |  | NOT NULL | &gt; 0 (128 / 320 / &gt;=900) | Tốc độ bit luồng âm thanh |
| 5 | `requires_premium` | `BOOLEAN` |  | NOT NULL | TRUE với lossless | Có yêu cầu gói Premium để mở stream không |

## Nhóm C — Playlist & Thư viện tương tác cá nhân (Bảng 14–22)

### 14 PLAYLISTS

Danh sách phát của người dùng & hệ thống

Thông tin đầu mục playlist; danh sách bài hát và thành viên cộng tác được chuẩn hóa sang Bảng 15 và Bảng 16

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | UUID | Mã định danh playlist |
| 2 | `name` | `VARCHAR(150)` |  | NOT NULL | Không rỗng | Tên playlist |
| 3 | `description` | `TEXT` |  | NULL | - | Mô tả nội dung playlist |
| 4 | `owner_id` | `VARCHAR(128)` | FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Chủ sở hữu playlist |
| 5 | `cover_url` | `TEXT` |  | NULL | URL hợp lệ | Ảnh bìa playlist |
| 6 | `is_public` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Cho phép cộng đồng tìm kiếm và xem |
| 7 | `is_collaborative` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Cho phép thành viên cùng chỉnh sửa bài |
| 8 | `last_edited_by` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Người chỉnh sửa playlist gần nhất |
| 9 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm tạo playlist |
| 10 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm cập nhật gần nhất |

### 15 PLAYLIST_SONGS

Bài hát trong Playlist — Đạt 1NF & xóa mảng lặp

Thay thế hoàn toàn cặp mảng dư thừa playlists.songIds và songs.playlistIds

**Khóa** — PK: (playlist_id, song_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `playlist_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; PLAYLISTS(id) ON DELETE CASCADE | Playlist chứa bài hát |
| 2 | `song_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; SONGS(id) ON DELETE CASCADE | Bài hát được thêm vào playlist |
| 3 | `position` | `INT` |  | NOT NULL | &gt;= 1 | Thứ tự phát bài hát trong playlist |
| 4 | `added_by` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Thành viên đã thêm bài hát này |
| 5 | `added_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm thêm bài hát |

### 16 PLAYLIST_MEMBERS

Thành viên cộng tác Playlist

Thay thế mảng playlists.memberIds bằng bảng quan hệ có phân vai trò cộng tác

**Khóa** — PK: (playlist_id, user_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `playlist_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; PLAYLISTS(id) ON DELETE CASCADE | Playlist cộng tác |
| 2 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng tham gia cộng tác |
| 3 | `member_role` | `VARCHAR(20)` |  | NOT NULL | editor \| viewer | Quyền thêm/sửa bài hay chỉ xem |
| 4 | `joined_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm tham gia playlist |

### 17 USER_FAVORITE_SONGS

Bài hát yêu thích của người dùng

Thay thế mảng users.favoriteSongIds gây phình tài liệu và lỗi tham chiếu

**Khóa** — PK: (user_id, song_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng nhấn yêu thích |
| 2 | `song_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; SONGS(id) ON DELETE CASCADE | Bài hát được yêu thích |
| 3 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm thêm vào mục yêu thích |

### 18 USER_RECENT_PLAYS

Lịch sử nghe nhạc trực tuyến

Chỉ lưu bài hát Cloud hợp lệ (bài local giữ riêng ở SQLite Room); đếm số lần nghe từng bài

**Khóa** — PK: (user_id, song_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người nghe nhạc |
| 2 | `song_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; SONGS(id) ON DELETE CASCADE | Bài hát Cloud đã nghe |
| 3 | `played_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm nghe gần nhất |
| 4 | `play_count_by_user` | `INT` |  | NOT NULL | &gt;= 1, DEFAULT 1 | Số lần người dùng này đã nghe bài |

### 19 USER_FOLLOWING_ARTISTS

Theo dõi nghệ sĩ

Thay thế mảng users.followedArtistIds thành quan hệ N-N chuẩn hóa

**Khóa** — PK: (user_id, artist_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng theo dõi |
| 2 | `artist_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; ARTISTS(id) ON DELETE CASCADE | Nghệ sĩ được theo dõi |
| 3 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm bắt đầu theo dõi |

### 20 USER_FOLLOWING_USERS

Quan hệ theo dõi giữa người dùng

Thay thế cặp mảng đối xứng users.followingIds & users.followerIds để loại bỏ lệch pha 2 chiều

**Khóa** — PK: (follower_uid, target_uid)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `follower_uid` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người đi theo dõi (khác target_uid) |
| 2 | `target_uid` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người được theo dõi |
| 3 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm bắt đầu theo dõi |

### 21 USER_SAVED_ALBUMS

Thư viện Album đã lưu

Thay thế mảng users.savedAlbumIds thành quan hệ N-N chuẩn 3NF

**Khóa** — PK: (user_id, album_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng lưu album |
| 2 | `album_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; ALBUMS(id) ON DELETE CASCADE | Album được lưu vào thư viện |
| 3 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm lưu album |

### 22 USER_SAVED_PLAYLISTS

Thư viện Playlist đã lưu & Ghim

Thay thế mảng users.savedPlaylistIds và bổ sung cờ ghim nhanh trên màn hình Thư viện

**Khóa** — PK: (user_id, playlist_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng lưu playlist |
| 2 | `playlist_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; PLAYLISTS(id) ON DELETE CASCADE | Playlist được lưu |
| 3 | `is_pinned` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Ghim playlist lên đầu thư viện |
| 4 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm lưu playlist |

## Nhóm D — Phòng nghe chung Live Jam (Bảng 23–25)

### 23 LISTENING_ROOMS

Phòng nghe chung đồng bộ thời gian thực

Quản lý trạng thái phát hiện tại của phòng Live Jam (chủ phòng, bài đang phát, vị trí mili-giây)

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | UUID | Mã định danh phòng nghe chung |
| 2 | `host_id` | `VARCHAR(128)` | FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Chủ phòng điều khiển phát nhạc |
| 3 | `room_name` | `VARCHAR(120)` |  | NOT NULL | Không rỗng | Tên phòng Live Jam |
| 4 | `is_active` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Phòng còn đang mở hay đã đóng |
| 5 | `current_song_id` | `VARCHAR(64)` | FK | NULL | FK -&gt; SONGS(id) ON DELETE SET NULL | Bài hát đang phát tại thời điểm hiện tại |
| 6 | `is_playing` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Đang phát hay đang tạm dừng |
| 7 | `position_ms` | `INT` |  | NOT NULL | &gt;= 0, DEFAULT 0 | Vị trí phát hiện tại (mili-giây) |
| 8 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm mở phòng |
| 9 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm đồng bộ trạng thái gần nhất |
| 10 | `is_discoverable` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Cho phép phòng xuất hiện trong kết quả tìm phòng |
| 11 | `play_requested` | `BOOLEAN` |  | NOT NULL | DEFAULT FALSE | Có yêu cầu phát đang chờ player của chủ phòng xác nhận |
| 12 | `member_count` | `INT` |  | NOT NULL | 1–6 | Tổng số thành viên, cập nhật cùng giao dịch với `room_members` |
| 13 | `member_change_uid` | `VARCHAR(128)` |  | NULL | Có sau lần thêm hoặc xóa thành viên | UID dùng để Rules đối chiếu giao dịch thành viên |
| 14 | `queue_revision` | `INT` |  | NOT NULL | DEFAULT 0 | Phiên bản hàng chờ, tăng khi thay đổi `room_queue` để phát hiện xung đột |

Firestore dùng ID của document làm ID phòng. Rules giới hạn phòng tối đa 6 người. Tên và nghệ sĩ của bài hiện tại được tra từ `current_song_id`. Khi chủ phòng đóng phòng, app đánh dấu `is_active = false`, xóa các document trong `room_members` và `room_queue` có cùng `room_id`, rồi xóa document phòng.

### 24 ROOM_MEMBERS

Thành viên đang nghe trong phòng Live Jam

Thay thế mảng listeningRooms.memberIds thành bảng liên kết chuẩn 1NF

**Khóa** — PK: (room_id, user_id)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `room_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; LISTENING_ROOMS(id) ON DELETE CASCADE | Phòng đang tham gia |
| 2 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Thành viên trong phòng |
| 3 | `joined_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm vào phòng |
| 4 | `last_seen` | `TIMESTAMP` |  | NOT NULL | Server time | Heartbeat của người tham gia, kể cả chủ phòng |

### 25 ROOM_QUEUE

Hàng đợi bài hát phòng Live Jam — Đạt 1NF

Thay thế mảng object listeningRooms.queue[] để truy vấn, sắp thứ tự và xóa bài an toàn

**Khóa** — PK: (room_id, position)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `room_id` | `VARCHAR(64)` | PK, FK | NOT NULL | FK -&gt; LISTENING_ROOMS(id) ON DELETE CASCADE | Phòng sở hữu hàng đợi |
| 2 | `position` | `INT` | PK | NOT NULL | &gt;= 1 | Số thứ tự trong hàng đợi phát |
| 3 | `song_id` | `VARCHAR(64)` | FK | NOT NULL | FK -&gt; SONGS(id) ON DELETE RESTRICT | Bài hát chờ phát |
| 4 | `added_by` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Người thêm bài vào hàng đợi |
| 5 | `added_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm đưa vào hàng đợi |

## Nhóm E — Thanh toán, Gói dịch vụ & Hạn mức sử dụng (Bảng 26–29)

### 26 PAYMENT_ORDERS

Đơn hàng thanh toán VNPay

Ghi nhận mọi giao dịch khởi tạo và kết quả IPN từ cổng VNPay; đã loại bỏ các cột thừa ở phiên bản chốt

**Khóa** — PK: order_id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `order_id` | `VARCHAR(64)` | PK | NOT NULL | Mã giao dịch nội bộ | Mã đơn hàng duy nhất gửi VNPay |
| 2 | `user_id` | `VARCHAR(128)` | FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE RESTRICT | Người dùng thực hiện thanh toán |
| 3 | `amount` | `BIGINT` |  | NOT NULL | &gt; 0 (VNĐ) | Số tiền thanh toán đơn hàng |
| 4 | `status` | `VARCHAR(20)` |  | NOT NULL | pending \| paid \| failed | Trạng thái giao dịch thanh toán |
| 5 | `vnp_transaction_no` | `VARCHAR(64)` |  | NULL | UNIQUE khi có | Mã giao dịch đối soát bên VNPay |
| 6 | `vnp_response_code` | `VARCHAR(16)` |  | NULL | 00 = Thành công | Mã phản hồi kết quả từ VNPay IPN |
| 7 | `vnp_pay_date` | `VARCHAR(20)` |  | NULL | yyyyMMddHHmmss | Thời điểm thanh toán VNPay trả về |
| 8 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm tạo đơn hàng |
| 9 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm cập nhật kết quả giao dịch |

### 27 SUBSCRIPTIONS

Lịch sử gói thuê bao Premium

Mỗi đơn hàng thành công (1-1 với order_id) sinh ra một chu kỳ hiệu lực gói Premium cho người dùng

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | UUID | Mã định danh chu kỳ thuê bao |
| 2 | `user_id` | `VARCHAR(128)` | FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE RESTRICT | Người dùng sở hữu gói |
| 3 | `order_id` | `VARCHAR(64)` | FK | NOT NULL | FK -&gt; PAYMENT_ORDERS(order_id), UNIQUE | Đơn hàng thanh toán gốc (quan hệ 1-1) |
| 4 | `amount` | `BIGINT` |  | NOT NULL | &gt; 0 (VNĐ) | Giá trị gói tại thời điểm kích hoạt |
| 5 | `status` | `VARCHAR(20)` |  | NOT NULL | active \| expired \| cancelled | Trạng thái hiệu lực của chu kỳ gói |
| 6 | `start_date` | `TIMESTAMP` |  | NOT NULL | Server time | Ngày bắt đầu hưởng quyền Premium |
| 7 | `end_date` | `TIMESTAMP` |  | NOT NULL | &gt; start_date | Ngày kết thúc hiệu lực gói |
| 8 | `cancelled_at` | `TIMESTAMP` |  | NULL | NULL nếu chưa hủy | Thời điểm Admin/User hủy gói |
| 9 | `cancellation_reason` | `TEXT` |  | NULL | - | Lý do hủy gói thuê bao |

### 28 TIER_POLICIES

Chính sách quyền lợi theo gói Free / Premium — Tách từ app_config

Đã chuyển can_multi_device_sync về đúng bảng chính sách gói (thay vì đặt nhầm trong USER_SETTINGS)

**Khóa** — PK: tier_code

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `tier_code` | `VARCHAR(20)` | PK | NOT NULL | free \| premium | Mã hạng gói dịch vụ |
| 2 | `preview_seconds` | `INT` |  | NOT NULL | &gt;= 0 (Free=30, Premium=0 full) | Thời lượng nghe thử bài Premium (giây) |
| 3 | `daily_ai_playlist_limit` | `INT` |  | NOT NULL | &gt;= 0 | Số lượt tạo AI Playlist tối đa/ngày |
| 4 | `can_stream_normal` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Quyền nghe nhạc 128 kbps |
| 5 | `can_stream_high` | `BOOLEAN` |  | NOT NULL | TRUE ở Premium | Quyền nghe nhạc 320 kbps |
| 6 | `can_stream_lossless` | `BOOLEAN` |  | NOT NULL | TRUE ở Premium | Quyền nghe nhạc chất lượng Lossless FLAC |
| 7 | `can_create_live_jam` | `BOOLEAN` |  | NOT NULL | TRUE ở Premium | Quyền tạo phòng nghe chung Live Jam |
| 8 | `can_join_live_jam` | `BOOLEAN` |  | NOT NULL | DEFAULT TRUE | Quyền tham gia phòng nghe chung Live Jam |
| 9 | `can_use_music_dna` | `BOOLEAN` |  | NOT NULL | TRUE ở Premium | Quyền xem thống kê Music DNA nâng cao |
| 10 | `can_multi_device_sync` | `BOOLEAN` |  | NOT NULL | TRUE ở Premium | Quyền đồng bộ hàng đợi phát đa thiết bị |

### 29 USER_DAILY_USAGE

Theo dõi hạn mức AI Playlist theo ngày

Đo mức tiêu thụ lượt tạo AI Playlist mỗi ngày của từng người dùng theo ngày UTC/Local

**Khóa** — PK: (user_id, date_key)

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `user_id` | `VARCHAR(128)` | PK, FK | NOT NULL | FK -&gt; USERS(uid) ON DELETE CASCADE | Người dùng tiêu thụ hạn mức |
| 2 | `date_key` | `DATE` | PK | NOT NULL | YYYY-MM-DD | Ngày thống kê hạn mức |
| 3 | `ai_playlists_used` | `INT` |  | NOT NULL | &gt;= 0, DEFAULT 0 | Số lượt AI Playlist đã tạo trong ngày |
| 4 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm cập nhật bộ đếm |

## Nhóm F — Phản hồi, nhật ký xuất dữ liệu GDPR và thông báo cá nhân (Bảng 30–32)

### 30 FEEDBACK_REPORTS

Góp ý tính năng, Báo lỗi ứng dụng & Báo lỗi bài hát — Thay CONTENT_REPORTS

Thay đổi mục đích từ báo cáo vi phạm chung chung sang tiếp nhận phản hồi thực tế của người nghe (góp ý UX, báo crash/lỗi phát, báo sai lời/mất audio bài hát)

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | UUID | Mã định danh phiếu góp ý / báo lỗi |
| 2 | `user_id` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Người gửi góp ý (NULL nếu gửi ẩn danh hoặc đã xóa TK) |
| 3 | `feedback_type` | `VARCHAR(30)` |  | NOT NULL | feedback \| bug_report \| song_issue | Phân loại: Góp ý / Lỗi app / Lỗi bài hát |
| 4 | `related_song_id` | `VARCHAR(64)` | FK | NULL | FK -&gt; SONGS(id) ON DELETE SET NULL | Bài hát liên quan (Chỉ có khi feedback_type = song_issue) |
| 5 | `title` | `VARCHAR(200)` |  | NOT NULL | Không rỗng | Tiêu đề tóm tắt góp ý hoặc lỗi gặp phải |
| 6 | `content` | `TEXT` |  | NOT NULL | Không rỗng | Nội dung chi tiết mô tả vấn đề / đề xuất |
| 7 | `device_info` | `VARCHAR(255)` |  | NULL | Model / Android API / AppVersion | Thông tin thiết bị giúp kỹ thuật tái hiện lỗi |
| 8 | `status` | `VARCHAR(20)` |  | NOT NULL | open \| in_progress \| resolved \| closed | Trạng thái tiếp nhận và xử lý phản hồi |
| 9 | `handled_by` | `VARCHAR(128)` | FK | NULL | FK -&gt; USERS(uid) ON DELETE SET NULL | Admin/Editor tiếp nhận và phản hồi |
| 10 | `admin_reply` | `TEXT` |  | NULL | NULL khi status = open | Nội dung phản hồi gửi lại người dùng |
| 11 | `created_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm người dùng gửi phiếu |
| 12 | `updated_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm cập nhật xử lý gần nhất |

### 31 DATA_EXPORT_LOGS

Nhật ký xuất dữ liệu cá nhân GDPR

Lưu vết ẩn danh bằng uid_hash (không giữ FK) mỗi khi người dùng xuất dữ liệu cá nhân theo quyền bảo mật GDPR

**Khóa** — PK: id

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(64)` | PK | NOT NULL | UUID | Mã định danh lượt xuất dữ liệu |
| 2 | `uid_hash` | `VARCHAR(128)` |  | NOT NULL | SHA-256 UID | Mã băm ẩn danh UID để không dính khóa ngoại sau xóa TK |
| 3 | `playlist_count` | `INT` |  | NOT NULL | &gt;= 0 | Số lượng playlist đã xuất trong gói dữ liệu |
| 4 | `favorite_songs_count` | `INT` |  | NOT NULL | &gt;= 0 | Số bài hát yêu thích đã xuất |
| 5 | `following_count` | `INT` |  | NOT NULL | &gt;= 0 | Số lượt theo dõi đã xuất |
| 6 | `exported_at` | `TIMESTAMP` |  | NOT NULL | Server time | Thời điểm thực hiện xuất dữ liệu |

### 32 USER_NOTIFICATIONS

Lịch sử thông báo cá nhân

Lưu trữ lịch sử thông báo của từng người dùng, hỗ trợ đồng bộ đa thiết bị, chống trùng thông báo và quản lý trạng thái đã đọc. Tách biệt với USER_DEVICES (chỉ lưu FCM Token) và USER_SETTINGS (chỉ lưu cấu hình thông báo).

Quan hệ: N–1 với USERS thông qua user_id; mỗi người dùng có nhiều thông báo.

Document ID: {user_id}__{dedup_key}

| STT | Tên thuộc tính | Kiểu logic | Khóa | Null | Miền giá trị / Ràng buộc | Mô tả nghiệp vụ |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `VARCHAR(256)` | PK | NOT NULL | {user_id}__{dedup_key} | Mã định danh thông báo, đồng thời là Document ID |
| 2 | `user_id` | `VARCHAR(128)` | FK | NOT NULL | FK → USERS(uid) | Chủ sở hữu thông báo |
| 3 | `dedup_key` | `VARCHAR(256)` |  | NOT NULL | Duy nhất trong phạm vi từng người dùng | Khóa chống lưu trùng thông báo theo sự kiện |
| 4 | `type` | `VARCHAR(30)` |  | NOT NULL | account \| security \| new_song \| new_album \| premium \| system | Phân loại thông báo |
| 5 | `title` | `VARCHAR(255)` |  | NOT NULL | Chuỗi văn bản | Tiêu đề thông báo |
| 6 | `body` | `TEXT` |  | NOT NULL | Chuỗi văn bản | Nội dung chi tiết thông báo |
| 7 | `song_id` | `VARCHAR(128)` |  | NULL | ID bài hát trong SONGS | Bài hát liên quan, dùng |

> **Ghi chú biên tập** — Bản Word kết thúc mô tả `song_id` ở chữ “dùng”. Phần mô tả có đề cập trạng thái đã đọc nhưng chưa liệt kê thuộc tính tương ứng. Bảng trên giữ nguyên 7 thuộc tính trong bản gốc.
