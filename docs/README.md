# Cơ sở dữ liệu GrandSoniq

Tài liệu thiết kế gồm **32 bảng Cloud** thuộc 6 phân hệ. [Phụ lục SQLite](sqlite.md) mô tả riêng 6 bảng lưu trên thiết bị Android.

[Đặc tả 32 bảng](schema.md) · [Ràng buộc toàn vẹn](constraints.md) · [Sơ đồ ERD](#erd)

## Tra cứu theo phân hệ

### Nhóm A · 01–07 (7 bảng)

Quản lý tài khoản, RBAC, Push FCM, phiên OTP + giới hạn gửi (bang6_7) & Đơn vị bản quyền

[01 USERS](schema.md#01-users) · [02 USER_ROLES](schema.md#02-user_roles) · [03 USER_SETTINGS](schema.md#03-user_settings) · [04 USER_DEVICES](schema.md#04-user_devices) · [05 EMAIL_VERIFICATIONS](schema.md#05-email_verifications) · [06 EMAIL_VERIFICATION_LIMITS](schema.md#06-email_verification_limits) · [07 PUBLISHERS](schema.md#07-publishers)

### Nhóm B · 08–13 (6 bảng)

Danh mục nhạc chuẩn 3NF, gắn publisher_id & tách chất lượng âm thanh 1NF

[08 GENRES](schema.md#08-genres) · [09 ARTISTS](schema.md#09-artists) · [10 ALBUMS](schema.md#10-albums) · [11 SONGS](schema.md#11-songs) · [12 SONG_ARTISTS](schema.md#12-song_artists) · [13 SONG_AUDIO_TIERS](schema.md#13-song_audio_tiers)

### Nhóm C · 14–22 (9 bảng)

Playlist & toàn bộ quan hệ tương tác N-N (loại bỏ mọi mảng dư thừa)

[14 PLAYLISTS](schema.md#14-playlists) · [15 PLAYLIST_SONGS](schema.md#15-playlist_songs) · [16 PLAYLIST_MEMBERS](schema.md#16-playlist_members) · [17 USER_FAVORITE_SONGS](schema.md#17-user_favorite_songs) · [18 USER_RECENT_PLAYS](schema.md#18-user_recent_plays) · [19 USER_FOLLOWING_ARTISTS](schema.md#19-user_following_artists) · [20 USER_FOLLOWING_USERS](schema.md#20-user_following_users) · [21 USER_SAVED_ALBUMS](schema.md#21-user_saved_albums) · [22 USER_SAVED_PLAYLISTS](schema.md#22-user_saved_playlists)

### Nhóm D · 23–25 (3 bảng)

Phòng nghe chung Live Jam đồng bộ thời gian thực & hàng đợi có thứ tự

[23 LISTENING_ROOMS](schema.md#23-listening_rooms) · [24 ROOM_MEMBERS](schema.md#24-room_members) · [25 ROOM_QUEUE](schema.md#25-room_queue)

### Nhóm E · 26–29 (4 bảng)

Thanh toán VNPay 1-1 với gói thuê bao, chính sách gói & hạn mức AI/ngày

[26 PAYMENT_ORDERS](schema.md#26-payment_orders) · [27 SUBSCRIPTIONS](schema.md#27-subscriptions) · [28 TIER_POLICIES](schema.md#28-tier_policies) · [29 USER_DAILY_USAGE](schema.md#29-user_daily_usage)

### Nhóm F · 30–32 (3 bảng)

Tiếp nhận góp ý và báo lỗi, ghi nhật ký xuất dữ liệu GDPR và lưu lịch sử thông báo cá nhân

[30 FEEDBACK_REPORTS](schema.md#30-feedback_reports) · [31 DATA_EXPORT_LOGS](schema.md#31-data_export_logs) · [32 USER_NOTIFICATIONS](schema.md#32-user_notifications)

## ERD

![Hình 2.1. Sơ đồ ERD tổng quan hệ thống GrandSoniq (32 bảng chuẩn 3NF qua 6 phân hệ A–F).](assets/erd-overview.png)

![Hình 2.2. Sơ đồ ERD chi tiết Nhóm A (Bảng 01–07) & Nhóm B (Bảng 08–13).](assets/erd-a-b.png)

![Hình 2.3. Sơ đồ ERD chi tiết Nhóm C (Bảng 14–22) & Nhóm D (Bảng 23–25).](assets/erd-c-d.png)

![Hình 2.4. Sơ đồ ERD chi tiết Nhóm E (Bảng 26–29) & Nhóm F (Bảng 30–32).](assets/erd-e-f.png)

## Nguồn

Chuyển từ `Bảng dữ liệu GrandSoniq - 32 bảng.docx`. Tài liệu mô tả thiết kế. Khi kiểm tra dữ liệu thực tế trên Firestore, hãy ghi nhận riêng các khác biệt so với đặc tả.
