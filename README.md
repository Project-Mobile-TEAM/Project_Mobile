# Project_Mobile

## Cài app để chat online với cả nhóm

Cần: Android Studio và một máy Android (emulator hoặc điện thoại thật bật USB debugging).

1. Android Studio → **File → New → Project from Version Control** → dán `https://github.com/Project-Mobile-TEAM/Project_Mobile.git` → Clone.
2. Chờ Gradle Sync xong, chọn emulator/điện thoại, bấm **Run ▶**.
3. Trong app: Đăng ký bằng số điện thoại → nhắn chủ server lấy mã OTP (chưa có SMS thật) → kết bạn và chat.

Có code mới: **Git → Pull**, rồi bấm Run lại.

App tự trỏ vào server chung (`backendBaseUrl` trong `gradle.properties`). Gọi thoại hiện chỉ chắc chạy khi hai máy cùng mạng.
