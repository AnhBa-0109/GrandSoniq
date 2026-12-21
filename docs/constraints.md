# Ràng buộc toàn vẹn

[Mục lục](README.md) · [Đặc tả 32 bảng](schema.md)

Sáu quy tắc dưới đây được trích từ mục 5 của tài liệu thiết kế. Xem thêm cột **Miền giá trị / Ràng buộc** trong từng bảng để kiểm tra các điều kiện ở cấp thuộc tính.

| Mã RBTV | Tên quy tắc | Biểu thức / Hành vi bắt buộc khi triển khai |
| --- | --- | --- |
| `RBTV-01` | Toàn vẹn thực thể &amp; duy nhất | USERS(email), PUBLISHERS(name), GENRES(name), SUBSCRIPTIONS(order_id) phải UNIQUE; USER_FOLLOWING_USERS bắt buộc follower_uid &lt;&gt; target_uid. |
| `RBTV-02` | Tham chiếu &amp; Cascade xóa TK | Khi xóa USERS(uid): CASCADE tới USER_ROLES, USER_SETTINGS, USER_DEVICES, EMAIL_VERIFICATIONS, EMAIL_VERIFICATION_LIMITS, Nhóm C, ROOM_MEMBERS, USER_DAILY_USAGE; RESTRICT nếu có PAYMENT_ORDERS/SUBSCRIPTIONS; SET NULL ở FEEDBACK_REPORTS &amp; PUBLISHERS(representative_uid). |
| `RBTV-03` | Kiểm duyệt bài hát &amp; Đơn vị phát hành | ALBUMS/SONGS chỉ phát hành khi moderation_status = 'approved'; khi status = 'rejected' bắt buộc có review_note; PUBLISHERS(status='suspended') không được gửi duyệt bài mới. |
| `RBTV-04` | Xác thực OTP &amp; Rate limit (bang6_7) | EMAIL_VERIFICATIONS: attempts trong [0..5], hết hạn sau 10 phút từ lúc SMTP chấp nhận, đang delivery_pending=true thì chưa xác thực được, verify xong xóa phiên OTP. EMAIL_VERIFICATION_LIMITS: tối đa 5 lượt/60 phút trong sent_at, giãn cách &gt;= 60s, pending.until giữ chỗ 120s. |
| `RBTV-05` | Gói cước &amp; Thanh toán VNPay | SUBSCRIPTIONS(end_date &gt; start_date); quan hệ 1-1 SUBSCRIPTIONS(order_id) -&gt; PAYMENT_ORDERS(order_id) chỉ kích hoạt khi status = 'paid'. |
| `RBTV-06` | Góp ý &amp; Báo lỗi (FEEDBACK_REPORTS) | Nếu feedback_type = 'song_issue' khuyến nghị bắt buộc related_song_id IS NOT NULL (FK -&gt; SONGS(id)); nếu status != 'open' khuyến nghị có handled_by IS NOT NULL. |
