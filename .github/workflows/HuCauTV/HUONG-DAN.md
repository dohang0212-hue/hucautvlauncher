# Hư Cấu TV: tạo file APK bằng GitHub

## 1. Chuẩn bị
- Giải nén file zip.
- Nếu muốn kênh MRT6 chạy: chép `mrt6-video.mp4` vào `app/src/main/assets/www/`
  (tải qua trang web GitHub thì mỗi file tối đa 25 MB).

## 2. Đưa lên GitHub
1. Đăng nhập github.com, chọn **New repository**, đặt tên (ví dụ `hucau-tv`), bấm **Create repository**.
2. Bấm **uploading an existing file**, kéo **toàn bộ nội dung bên trong** thư mục vừa giải nén vào
   (file `settings.gradle` phải nằm ngay ở thư mục gốc của repo), rồi bấm **Commit changes**.
3. Kiểm tra repo có file `.github/workflows/build.yml`. Thư mục `.github` là thư mục ẩn nên hay bị sót.
   Nếu thiếu: **Add file > Create new file**, gõ tên `.github/workflows/build.yml`,
   dán toàn bộ nội dung file `build.yml.txt` vào, rồi **Commit changes**.

## 3. Lấy file APK
1. Mở tab **Actions**, chọn **Build APK**. Nếu chưa tự chạy, bấm **Run workflow**.
2. Chờ đến khi có dấu tích xanh, bấm vào lần chạy đó.
3. Ở mục **Artifacts**, tải **HuCauTV-apk**, giải nén để lấy `app-debug.apk`.

Nếu có dấu X đỏ: bấm vào lần chạy, chụp phần báo lỗi màu đỏ và gửi lại để sửa.

## 4. Cài lên Android TV
- Chép APK vào USB, mở bằng ứng dụng quản lý file trên TV.
- Bật cho phép **cài ứng dụng không rõ nguồn gốc** khi TV hỏi.

## Lưu ý
- Cần Android 5.0 trở lên, WebView (Android System WebView) đã cập nhật. TV cần có mạng.
- Đây là bản APK thử nghiệm (debug). Mỗi lần build có chữ ký khác, nên **gỡ bản cũ trước khi cài bản mới**.
- Sửa giao diện: thay file `app/src/main/assets/www/index.html` rồi chờ GitHub build lại.
- Tìm bằng giọng nói cần TV có sẵn trình nhận dạng giọng nói.
