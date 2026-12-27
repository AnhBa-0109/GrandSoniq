# 21. Kiểm thử thủ công quyền truy cập playlist

GrandSoniq Android · Nhánh `feat/playlist-access` · Nền `e129fdb` · 27/12/2026

**Đã chạy một phần trên máy thật M2012K11AG, xem mục 6.** Đánh dấu từng dòng sau khi thử. Kết quả kiểm thử tự động và kết quả trên điện thoại được ghi riêng.

## 1. Chuẩn bị

- APK debug sau khi build nằm tại `app/build/outputs/apk/debug/app-debug.apk`. Ghi mã commit, thời điểm build và phiên bản Rules thực tế vào biên bản.
- Chọn môi trường thử đã được nhóm thống nhất. APK debug dùng cấu hình Firebase của bản build. Chạy Emulator trên máy tính không tự chuyển ứng dụng sang Emulator.
- Có thể kiểm tra bố cục, lựa chọn mặc định và nút Hủy khi chưa có Rules mới. **Chỉ kiểm tra quyền thực tế trên dự án thử đã dùng bộ Rules cùng phiên bản với app.** Không thử công khai playlist cá nhân thật. Không dùng tài khoản quản trị để thay cho người dùng thông thường.
- Chuẩn bị A (chủ), B (người được mời), C (người ngoài). A theo dõi B trong mục Bạn bè để B xuất hiện trong danh sách chọn. C chưa từng được mời. Dùng hai điện thoại hoặc các phiên đăng nhập tách biệt. Nếu dùng chung một máy, đăng xuất trước khi đổi tài khoản.
- Tạo playlist mẫu **QA21 – Mưa – ngày giờ** với hai bài được duyệt. Chuẩn bị thêm playlist AI có 7 bài và một playlist trống. Chỉ dùng mô tả thử. Không dùng lại tên hoặc ID playlist thật trong ảnh lỗi.
- Khi kiểm tra Firestore, đối chiếu đúng ID tại `playlists/{id}`, các dòng `playlist_songs` có cùng `playlist_id` và `playlist_members/{id}__{uid}`. Không dùng khả năng xem trong Firebase Console để kết luận B hoặc C có quyền.

## 2. Chạy nhanh trên điện thoại

Thực hiện theo thứ tự với cùng một playlist. Khi đã chuyển sang công khai ở bước 2, lưu liên kết trước khi chuyển sang chế độ giới hạn.

| Đạt | Mã | Thao tác | Kết quả mong đợi |
|---|---|---|---|
| ☐ | P01 | A vào Thư viện → tạo playlist. Nhập tên, chưa chọn quyền. Chọn **Riêng tư**, tạo rồi thêm bài | Lúc đầu có bốn lựa chọn và nút tạo chưa bật. Sau khi tạo, nhãn Riêng tư, chia sẻ công khai tắt, `is_public=false` |
| ☐ | P02 | A bấm nhãn → Công khai → Lưu. Sao chép liên kết rồi gửi cho C bằng kênh thử | C mở đúng playlist, nghe được. Không thể chỉnh bài hoặc mời người. A không gặp lỗi quyền |
| ☐ | P03 | A mở menu ba chấm → Quyền truy cập → Chia sẻ giới hạn → chọn B → Chỉ nghe → Lưu | Nhãn chuyển sang Giới hạn. `is_public=false`, B có `member_role=listener`. Chủ vẫn thấy đủ bài |
| ☐ | P04 | B mở playlist từ thông báo hoặc Thư viện. C mở lại đường dẫn P02 sau khi đóng màn hình cũ | B nghe được nhưng không có quyền thêm, xóa, đổi thứ tự. C không thấy nội dung. Không tự nâng B thành cộng tác viên |
| ☐ | P05 | A đổi B sang Cộng tác viên. B thêm một bài, sắp xếp lại, xóa bài vừa thêm | B sửa danh sách được, A thấy thay đổi. B không được đổi tên, ảnh, quyền, mời người hoặc xóa playlist |
| ☐ | P06 | B giữ màn hình mở. A đổi B về Chỉ nghe | B vẫn nghe được. Nút chỉnh bài biến mất. Không ghi được thay đổi mới |
| ☐ | P07 | A chọn Riêng tư và lưu. Hủy hộp xác nhận, kiểm tra B. Làm lại rồi xác nhận | Hủy giữ quyền B. Xác nhận thu hồi quyền B. B không thể tiếp tục xem danh sách hoặc mở lại bằng liên kết cũ |
| ☐ | P08 | A mở playlist riêng tư → Mời bạn → B → Lưu. C thử mở cùng lúc | B được cấp quyền chỉ nghe, C bị chặn. Playlist không chuyển công khai trong quá trình mời |
| ☐ | P09 | A bỏ chọn B là người cuối cùng → Lưu → xác nhận. Đóng hẳn app và mở lại | Nhãn Riêng tư. Không còn bản ghi của B. Nếu còn bản ghi chủ thì vẫn là Riêng tư |
| ☐ | P10 | A chuyển lại Công khai. B mở liên kết cũ hoặc thông báo trước đây | B nghe như người ngoài. Quyền cộng tác cũ không tự khôi phục |

## 3. Từng nơi tạo playlist

Với **mỗi dòng**, thử cả bốn chế độ, dùng tên riêng cho mỗi lượt. Kiểm tra chế độ sau khi đóng app và mở lại. Công khai là chế độ duy nhất có `is_public=true`. Bạn bè yêu cầu `friends_only=true` và không tự cấp quyền chỉnh sửa. Chia sẻ giới hạn yêu cầu ít nhất một người, mặc định chỉ nghe. Nếu hủy bảng chọn thì giữ nguyên lựa chọn trước đó.

| Công khai | Riêng tư | Bạn bè | Giới hạn | Mã | Nơi tạo | Điểm kiểm tra thêm |
|---|---|---|---|---|---|---|
| ☐ | ☐ | ☐ | ☐ | T01 | Thư viện → Tạo playlist | Tên rỗng không lưu. Tạo được playlist không có bài |
| ☐ | ☐ | ☐ | ☐ | T02 | Hồ sơ → Tạo playlist | Playlist riêng tư vẫn có trong Thư viện của A. C không thấy trong Hồ sơ A. Kiểm tra cả cài đặt ẩn mục playlist của Hồ sơ |
| ☐ | ☐ | ☐ | ☐ | T03 | AI Playlist → tạo kết quả → lưu | Nhập câu thử riêng biệt. Bỏ trống mô tả, xác nhận câu nhập không tự xuất hiện trong mô tả. Thử lại với mô tả tự nhập. Kiểm tra danh sách 7 bài |
| ☐ | ☐ | ☐ | ☐ | T04 | Trình phát → Hàng đợi → Lưu playlist | Kiểm tra tên, mô tả, thứ tự bài và việc bỏ qua bài chỉ có trên máy |
| ☐ | ☐ | ☐ | ☐ | T05 | Chi tiết playlist AI hoặc hệ thống có nút lưu bản sao | Bản sao có ID mới, A là chủ. Bản nguồn và quyền của người khác không đổi |
| ☐ | ☐ | ☐ | ☐ | T06 | Bạn bè → Blend → Lưu playlist | Hiện lựa chọn trước khi ghi. Giữ được tên và mô tả đã nhập |

Nếu thấy lối tạo nhanh từ menu thêm bài, chạy cả bốn lượt và ghi rõ đường đi. Không tính ca không xuất hiện trên thiết bị là đã đạt.

## 4. Lỗi, đồng bộ và dữ liệu cũ

| Đạt | Mã | Thao tác | Kết quả mong đợi |
|---|---|---|---|
| ☐ | E01 | Tái hiện ảnh cũ bằng playlist AI. Mở chi tiết, chờ ổn định. Sau đó bấm đổi chế độ, thử tiếp từ menu | Ghi chính xác lỗi xảy ra khi mở, khi bấm Lưu hay sau khi ghi. Chủ hợp lệ đổi được cả hai chiều, đủ 7 bài, không hiện chuỗi lỗi Firebase |
| ☐ | E02 | Tắt mạng sau khi mở bảng quyền, đổi và bấm Lưu. Bật lại mạng và thử lại | Không báo thành công giả. Giữ lựa chọn. Sau khi thử lại, chế độ đúng và không tạo thêm playlist |
| ☐ | E03 | Bấm Hủy khi đang chọn bạn. Mở lại, chọn hai người và bấm Lưu liên tiếp | Hủy không ghi. Không tạo trùng người. Gỡ một người vẫn giữ Giới hạn cho người còn lại |
| ☐ | E04 | Mở cùng playlist bằng A trên hai thiết bị. Thiết bị 1 mở bảng quyền. Thiết bị 2 lưu quyền khác. Thiết bị 1 lưu lựa chọn cũ | Báo quyền đã thay đổi. Mở lại để kiểm tra trước khi lưu tiếp. Không mất thay đổi của thiết bị 2 |
| ☐ | E05 | Thiết bị 1 sửa mô tả. Thiết bị 2 đổi quyền rồi thiết bị 1 lưu mô tả | Mô tả mới và quyền mới cùng tồn tại. Tên, ảnh, chủ, ngày tạo và thứ tự bài không bị thay ngoài ý muốn |
| ☐ | E06 | C lưu playlist công khai. A chuyển riêng tư. C kiểm tra Thư viện, tìm kiếm, Hồ sơ, liên kết cũ rồi mở lại app | C không mở được nội dung bị thu hồi. Những playlist khác C vẫn được phép xem không bị mất |
| ☐ | E07 | A đăng xuất, C đăng nhập trên cùng máy và thử nút quay lại, lịch sử và liên kết | Không lộ dữ liệu của A qua màn hình cũ. Kiểm tra riêng khi online và offline |
| ☐ | E08 | Dùng dữ liệu mẫu có `viewer`, `collaborator_ids`, `members` hoặc `member_roles` cũ. Hạ quyền hoặc gỡ B rồi mở lại | `viewer` chỉ nghe. Sau lần chuyển quyền, `access_version` tăng. B không lấy lại quyền qua trường cũ |
| ☐ | E09 | Dùng danh sách chỉ có chủ, sau đó mô phỏng lỗi đọc thành viên trên môi trường thử | Không tính chủ là người được mời. Lỗi đọc không được hiểu là đã thu hồi hết quyền |
| ☐ | E10 | A xóa playlist thử sau khi mời và thêm bài | Playlist và các quan hệ thử đã được xóa. B không mở lại được |
| ☐ | E11 | Kiểm tra tiếng Việt, tiếng Anh, cỡ chữ lớn, màn hình nhỏ, bàn phím mở và xoay màn hình | Đọc được đủ nhãn, cuộn tới nút Lưu, không lưu nhầm chế độ |
| ☐ | E12 | Mở BXH → Xem thêm, theo dõi nhà phát hành, mở bài hát và playlist công khai khác | Các tính năng ngoài playlist vẫn dùng được sau khi thay Rules |
| ☐ | E13 | Trên dữ liệu thử có dưới 15 playlist công khai, A tạo một playlist công khai và một riêng tư chứa cùng bài. C mở trang nghệ sĩ của bài đó | Mục liên quan chỉ hiện playlist công khai. Sau khi A chuyển cả hai sang riêng tư, tải lại trang thì C không thấy playlist nào của A |
| ☐ | E14 | Trong môi trường thử, chuẩn bị 7 bài đã duyệt và 1 bài bị ẩn trong cùng playlist. B chưa có cache mở từ lời mời | B thấy 7 bài hợp lệ. Bài bị ẩn không làm mất toàn bộ danh sách |
| ☐ | E15 | B đang kéo đổi thứ tự. A xóa một bài và hạ B từ cộng tác viên xuống chỉ nghe. B thả tay | Hiển thị đúng thứ tự từ máy chủ, không khôi phục bài cũ và không ghi thay đổi từ thao tác kéo |
| ☐ | E16 | B có 5 playlist giới hạn với quyền cộng tác. Từ trình phát mở danh sách thêm bài. C mở cùng màn hình | B thấy đủ 5 playlist và số bài, C không thấy các playlist này |
| ☐ | E17 | B đã mở playlist, đóng lại và mất mạng. A thu hồi quyền. B mở lại khi mất mạng rồi kết nối lại và thử lại | Không hiển thị nội dung cũ từ bộ nhớ đệm. Không chờ tải vô hạn. Khi có mạng, B nhận thông báo không có quyền |

### Kiểm tra Bạn bè và người được chọn

Dùng tài khoản thử. A bật hiển thị playlist trên hồ sơ. Ban đầu A và B theo dõi nhau, C chỉ theo dõi A.

| Đạt | Mã | Thao tác | Kết quả mong đợi |
|---|---|---|---|
| ☐ | F01 | A tạo playlist Bạn bè. B và C mở hồ sơ A | B thấy đúng nhãn và nghe được. C không thấy. Không cấp quyền sửa cho B |
| ☐ | F02 | A hoặc B bỏ theo dõi rồi B mở lại liên kết cũ | B không đọc được playlist hoặc danh sách bài. Khi khôi phục theo dõi hai chiều B nghe lại được |
| ☐ | F03 | A chuyển sang Chia sẻ giới hạn, chỉ chọn B. B bỏ theo dõi A | B vẫn có quyền đã được mời. Bạn bè khác không tự được cấp quyền |
| ☐ | F04 | Chọn Giới hạn trong màn hình tạo, thử xác nhận khi chưa chọn ai, rồi chọn B và Hủy | Không thể xác nhận rỗng. Hủy không thay đổi quyền và không gửi lời mời |
| ☐ | F05 | A chọn B làm cộng tác viên khi tạo. Chuyển từ Giới hạn sang Bạn bè và xác nhận | Quyền chỉnh sửa bị thu hồi. B chỉ nghe được nếu đang theo dõi hai chiều |
| ☐ | F06 | Hồ sơ A có hai playlist trùng tên thuộc hai chế độ khác nhau. B mở từng dòng | Đúng ID và nội dung từng playlist. Ẩn mục playlist trên hồ sơ thì không hiện cả hai |
| ☐ | F07 | Đổi ngôn ngữ Việt và Anh, phóng to chữ, mở bàn phím tìm người trên màn hình hẹp | Bốn lựa chọn và nút lưu đọc được. Thao tác ở chi tiết tự xuống dòng, không bị cắt chữ |

## 5. Kiểm tra tự động bổ trợ

Ngày 27/12/2026 lúc 14:22:44 giờ Việt Nam, dự án `grandsoniq` chuyển từ Rules `f2e8848a-7b23-4667-bce9-7b8e80813909` sang `85556b7d-ddee-4ab7-8e43-0e2d4d14e8df`. Đã đọc lại mã nguồn sau Publish và xác nhận khớp bản đã ghép. Chỉ thay đổi khối quyền `playlists`, `playlist_songs`, `playlist_members` và hàm hỗ trợ của chúng. Các phần khác, kể cả Live Jam, giữ nguyên.

Emulator tái hiện lỗi đọc chung bài đã duyệt và bài bị ẩn. Ca chủ playlist AI đổi quyền với 7 bài đã duyệt thành công trên dữ liệu mô phỏng. Vẫn cần đối chiếu E01 trên thiết bị thật.

Từ thư mục gốc dự án trên PowerShell

```powershell
./gradlew.bat :app:assembleDebug :app:testDebugUnitTest --tests "*Playlist*"
```

Bộ test [playlist-access.emulator.cjs](../scripts/firebase/test/playlist-access.emulator.cjs) dùng dự án giả `demo-grandsoniq`, kết nối cố định `127.0.0.1:8197`. Test xóa dữ liệu của dự án giả trên Emulator trước khi tạo mẫu. Dùng phiên Emulator riêng. Không cần khóa dịch vụ.

Nếu đã có Firebase CLI, mở cửa sổ thứ nhất tại gốc repo và cấu hình Emulator riêng trong thư mục tạm

```powershell
$qa = Join-Path $env:TEMP "grandsoniq21-test"
New-Item -ItemType Directory -Force $qa
'{"emulators":{"firestore":{"host":"127.0.0.1","port":8197},"ui":{"enabled":false}}}' | Set-Content -Encoding ascii (Join-Path $qa "firebase.json")
firebase emulators:start --only firestore --project demo-grandsoniq --config (Join-Path $qa "firebase.json")
```

Ở cửa sổ thứ hai, cũng từ gốc repo

```powershell
$qa = Join-Path $env:TEMP "grandsoniq21-test"
npm.cmd install --prefix $qa --no-audit --no-fund --ignore-scripts @firebase/rules-unit-testing@5 firebase@12
$env:NODE_PATH = Join-Path $qa "node_modules"
node scripts/firebase/test/playlist-access.emulator.cjs
```

Test tự nạp [firestore.rules](../firestore.rules) trong repo. Dừng Emulator bằng Ctrl+C khi hoàn tất. Trước khi phát hành, so sánh Rules đang chạy với bản gốc của nhánh, ghép các thay đổi mới của nhóm và chạy lại kiểm thử. Không Publish đè bản khác vừa được nhóm cập nhật.

## 6. Biên bản thử

### Quyền riêng tư hồ sơ · APK 7de00449 · Rules a584e8e1 · 27/12/2026

Đã cài bản sửa tên thành viên, nhãn trợ năng và công tắc hiển thị trên M2012K11AG. Đạt 346 unit test. Rules mới chỉ thêm `profile_visibility/{uid}`. Giữ `user_settings` riêng tư. Firebase Client SDK với hai tài khoản demo đã xác nhận tắt và bật lại từng cờ `show_playlists` và `show_follow_lists`, không làm mất quyền nghe playlist công khai. Đã khôi phục giá trị ban đầu và xóa playlist thử. Chưa thao tác công tắc trên tài khoản cá nhân trên máy.

Các bước kiểm tra bổ sung trên hai phiên đăng nhập dùng bản mới

1. A mở Hồ sơ → Quyền riêng tư. B mở hồ sơ A và giữ màn hình. Tắt Danh sách phát ở A. Kiểm tra B mất mục playlist, nhưng vẫn mở được playlist công khai qua đường dẫn cũ. Bật lại rồi kiểm tra B chỉ thấy playlist công khai và playlist Bạn bè nếu đang theo dõi hai chiều.
2. Tắt Theo dõi. Kiểm tra B không mở được danh sách, số lượng vẫn hiện và A vẫn xem được danh sách của mình. Không thay đổi các cờ lịch sử nghe và playlist.
3. Trên playlist cá nhân, kiểm tra tên thành viên demo và tên chủ hiển thị đúng. Dùng TalkBack kiểm tra nút chia sẻ đọc đúng chế độ Bạn bè, Chia sẻ giới hạn và Riêng tư.
4. Với tài khoản cũ đã ẩn mục nhưng chưa có bản cờ mới, mở hồ sơ của chính chủ bằng bản mới khi có mạng để đồng bộ. Trước đó nếu không thể xác minh lựa chọn, người xem không được thấy dữ liệu ẩn.

### M2012K11AG · APK 28771d06 · Rules 79bcbb2e

Đã cài và kiểm thử trực tiếp trên máy thật bằng Demo Free. Thư viện hiện đủ bốn chế độ. Hủy chọn người giữ nguyên tên. Tạo playlist Bạn bè, thêm một bài rồi chuyển sang Riêng tư và Công khai thành công. Tài khoản chưa theo dõi ai nên dùng Firebase Client SDK cấp quyền nghe cho Demo Premium trên playlist thử. Màn hình đang mở tự chuyển sang Chia sẻ giới hạn và hiện hai thành viên. Đã đổi vai trò thành cộng tác viên trên máy và xác minh giá trị `editor` trên máy chủ. Thao tác chuyển về Riêng tư hiện cảnh báo, sau khi xác nhận Premium không đọc được danh sách bài. Khởi động lại app vẫn hiện Riêng tư và một bài. Đã xóa playlist thử trên máy, truy vấn Firebase xác nhận không còn playlist mang tên thử.

Chưa thử chọn người từ danh sách đang theo dõi hoặc hai tài khoản theo dõi nhau trên máy này. Tên thành viên Premium hiển thị dạng dự phòng “Thành viên (demo_p)”. Mô tả trợ năng của nút chia sẻ bị vô hiệu hóa vẫn dùng chữ “riêng tư” cho cả Bạn bè và Chia sẻ giới hạn.

**Bản bốn chế độ, 15:07:36 ngày 27/12/2026 (giờ Việt Nam).** Đã Publish Rules `79bcbb2e-d556-469b-8afe-18ffc32205db` thay bản `85556b7d-ddee-4ab7-8e43-0e2d4d14e8df`. Đọc lại toàn bộ bản đang chạy cho kết quả giống hệt nội dung đã ghép, giữ nguyên các phần ngoài playlist.

- Firestore Emulator đạt 12 nhóm, gồm kiểm tra theo dõi một chiều, hai chiều, hủy theo dõi, quyền cũ và hủy toàn bộ lần tạo nếu quyền của một người không hợp lệ.
- Firebase thật dùng hai tài khoản demo không theo dõi hai chiều. Đã xác nhận tài khoản thứ hai không đọc được playlist Bạn bè, truy cập được khi chuyển công khai, chỉ sửa được bài khi được cấp quyền cộng tác, không còn quyền sau khi bị gỡ. Đã dọn dữ liệu thử. Không thay đổi quan hệ theo dõi thật.
- Bản debug `GrandSoniq-Playlist-4-28771d06.apk` đạt 345 unit test và 6 ca giao diện trên Pixel 6 ảo API 33. Đã thử chữ tiếng Việt ở 130% trên vùng rộng 296 dp. Bản này đã chép vào Download trên Redmi 13 và xác minh SHA-256, chưa cài trên máy thật.
- Các ô thủ công phía trên dành riêng cho kiểm tra trực tiếp, không đánh dấu dựa trên kết quả SDK.

### Lần kiểm tra trước khi thêm chế độ Bạn bè

Ngày 27/12/2026 đã kiểm tra trực tiếp Rules `85556b7d-ddee-4ab7-8e43-0e2d4d14e8df` bằng Firebase Client SDK với hai tài khoản demo Free (A) và Premium (B). A tạo playlist thử có 7 bài đã duyệt. B bị chặn khi riêng tư, đọc được khi công khai, nghe được nhưng không sửa được khi chỉ nghe. Khi được cấp quyền cộng tác, B đổi được vị trí bài và vẫn bị chặn đổi chế độ công khai. Sau khi hạ quyền, B không sửa được. Sau khi thu hồi, B không đọc được playlist hoặc danh sách bài, A vẫn đọc đủ 7 bài. Đã xóa playlist và các liên kết thử. Đây là kết quả kiểm tra quyền qua SDK. Các ca giao diện trên điện thoại vẫn cần kiểm tra riêng.

| Ngày giờ | Build và phiên bản Rules | Thiết bị | Mã ca | Kết quả | Bước lỗi đầu tiên và bằng chứng |
|---|---|---|---|---|---|
| … | … | … | … | Chưa thử / Đạt / Lỗi / Bị chặn | … |

Nếu gặp lỗi, ghi loại thao tác, thời điểm, trạng thái mạng, vai trò, giá trị trước và sau. Che tên tài khoản, UID, token và dữ liệu thật trong ảnh hoặc log. Chỉ đánh dấu đạt khi đã kiểm tra cả phía người được cấp quyền và người ngoài.
