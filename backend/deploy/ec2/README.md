# Triển khai backend lên AWS EC2 (Ubuntu 24.04), không tên miền

Chạy HTTP thẳng vào `http://16.178.116.241:8080/`. Chỉ dùng cho demo/đồ án: mật khẩu và JWT đi không mã hóa, và chỉ APK **Debug** kết nối được (Release chặn HTTP).
Muốn HTTPS/Release thì cần tên miền + Nginx + certbot (chưa làm).

## 1. AWS Console
1. EC2 → Launch instance: Ubuntu 24.04, `t3.small`, tạo key pair `.pem`, ổ 20GB.
2. Security Group inbound: 22 (My IP), **8080 (0.0.0.0/0)**.
3. Elastic IPs → Allocate → Associate vào instance (IP không đổi khi tắt/bật máy).
4. Supabase: nếu có giới hạn IP, cho phép Elastic IP này.

## 2. Cài máy chủ
```bash
ssh -i key.pem ubuntu@16.178.116.241
sudo apt update && sudo apt install -y openjdk-17-jre-headless
sudo useradd -r -m -d /opt/utechat utechat
sudo mkdir -p /opt/utechat/data/media && sudo chown -R utechat:utechat /opt/utechat
```

## 3. Build & upload lần đầu (từ máy dev)
```powershell
cd backend; .\mvnw.cmd -DskipTests package
scp -i key.pem target/backend-1.0.0.jar ubuntu@16.178.116.241:/tmp/backend.jar
scp -i key.pem ..\.env ubuntu@16.178.116.241:/tmp/.env
scp -i key.pem deploy/ec2/utechat-backend.service ubuntu@16.178.116.241:/tmp/
```
Trên EC2:
```bash
sudo mv /tmp/backend.jar /tmp/.env /opt/utechat/ && sudo chown utechat:utechat /opt/utechat/{backend.jar,.env} && sudo chmod 600 /opt/utechat/.env
sudo nano /opt/utechat/.env   # thêm 3 dòng bên dưới
```
```
JWT_SECRET=<openssl rand -hex 32>
TOTP_ENCRYPTION_KEY=<openssl rand -hex 32>
MEDIA_STORAGE_DIR=/opt/utechat/data/media
```
```bash
sudo cp /tmp/utechat-backend.service /etc/systemd/system/
sudo systemctl daemon-reload && sudo systemctl enable --now utechat-backend
curl http://127.0.0.1:8080/api/health/ready     # kỳ vọng 200
```
Từ trình duyệt máy bạn: `http://16.178.116.241:8080/api/health/ready`.

## OTP
Không trả OTP qua API. Xin OTP trong app xong, xem trên server:
```bash
cd /opt/utechat/otp-local && sudo watch -n 2 'tail -n +1 $(ls -t *.txt | head -10)'
```
(tên file = số điện thoại bỏ dấu +; file giữ mã mới nhất của số đó)

## 4. App Android (Debug)
```powershell
# IP đã đặt sẵn trong gradle.properties: mở Android Studio, bấm Run là xong.
.\gradlew.bat installDebug
```

## 5. CI/CD (GitHub Actions)
`.github/workflows/backend-deploy.yml`: push vào `main` có đổi `backend/**` → test + build jar → scp → restart → kiểm `/api/health/ready`.
`.github/workflows/ci.yml`: push nhánh nào cũng chạy test Android + backend và lưu APK debug (tab Actions → Artifacts); không cần secret.

Secrets (repo → Settings → Secrets and variables → Actions):
- `EC2_SSH_KEY` (bắt buộc): toàn bộ nội dung file `.pem`, gồm cả dòng BEGIN/END.
- `EC2_HOST`, `EC2_USER` (chỉ khi đổi server): mặc định `16.178.116.241` và `ubuntu`.

Mật khẩu Supabase, `JWT_SECRET`, `TOTP_ENCRYPTION_KEY`, `COTURN_*` nằm ở `/opt/utechat/.env` trên server, không đưa lên GitHub.
Cổng 22 phải cho GitHub runner vào (IP đổi liên tục): mở 22 cho `0.0.0.0/0` chỉ với key-auth, hoặc bỏ CI và deploy tay theo bước 3.

## Coturn (gọi thoại khác mạng)
Làm sau, xem `../coturn/README.md`; cần Elastic IP thứ hai. Chưa có thì chỉ gọi được khi cùng mạng.
