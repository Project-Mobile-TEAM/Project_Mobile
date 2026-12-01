---
phase: "08"
plan: "02"
title: "Báo cáo kiểm thử TV2 — Phase 3 (Auth/2FA/Thiết bị/Hồ sơ/i18n) & Dịch ML Kit"
owner: "Thành viên 2"
status: completed-with-notes
---

# Báo cáo kiểm thử 08-02 (TV2)

## Thông tin phiên test

| Mục | Giá trị |
|---|---|
| Người test | (điền tên) — chạy tự động qua adb, Claude hỗ trợ |
| Ngày test | 2026-12-01 |
| Nhánh / commit | `planning` @ `70d0c1f` (APK build `-PuseFakeData=false`) |
| Backend | Spring Boot + Supabase `V9` (`cd backend && .\mvnw.cmd spring-boot:run`) |
| Build APK | `.\gradlew.bat installDebug -PuseFakeData=false` |
| Thiết bị 1 | Emulator `Medium_Phone_API_37.0` (emulator-5556) |
| Thiết bị 2 | Emulator `Pixel_10_Pro` (emulator-5554) |
| App Authenticator | Không dùng app; mã TOTP tính từ secret hiển thị trong app (RFC 6238, SHA-1, 30 giây) |

Quy ước kết quả: `PASS` · `FAIL` · `BLOCKED` · `N/A` · `TODO` (chưa test).

## Tổng hợp

| Nhóm | Số TC | PASS | FAIL | BLOCKED | TODO |
|---|---|---|---|---|---|
| A. Splash, Đăng ký, Đăng nhập | 3 | 3 | 0 | 0 | 0 |
| B. 2FA, F-04, Thiết bị | 3 | 3 | 0 | 0 (riêng F-04 trong TC-05 chưa test được) | 0 |
| C. Hồ sơ, Tài khoản, UI | 3 | 3 | 0 | 0 | 0 |
| D. Dịch ML Kit | 2 | 2 | 0 | 0 | 0 |
| **Tổng** | **11** | **11** | **0** | **0** | **0** |

Ghi chú tổng quát: 11/11 TC đạt tiêu chí chính, nhưng có 4 điểm cần xử lý/xác nhận (xem "Danh sách bug") và 3 mục con chưa kiểm được (F-04, đổi avatar, hộp thoại xác nhận 4G).

---|---|---|---|---|---|
| A. Splash, Đăng ký, Đăng nhập | 3 | | | | 3 |
| B. 2FA, F-04, Thiết bị | 3 | | | | 3 |
| C. Hồ sơ, Tài khoản, UI | 3 | | | | 3 |
| D. Dịch ML Kit | 2 | | | | 2 |
| **Tổng** | **11** | | | | **11** |

---

## Phần A — Splash, Đăng ký, Đăng nhập & Khôi phục mật khẩu

| TC | Nội dung | Kỳ vọng | Kết quả | Ghi chú / Bug | Ảnh |
|---|---|---|---|---|---|
| TC-8.2.01 | `SplashFragment` & giữ phiên: mở app khi chưa đăng nhập; đăng nhập xong tắt hẳn app rồi mở lại | Chưa đăng nhập → Login; có JWT 30 ngày → vào thẳng danh sách Tin nhắn | PASS | Chưa đăng nhập: Splash → Login (mở 2 lần, kể cả sau khi tắt hẳn app). Đã đăng nhập: tắt hẳn app rồi mở lại vào thẳng Chats. | evidence/08-02/TC-8.2.01_*.png |
| TC-8.2.02 | Đăng ký SĐT E.164, cooldown OTP, `CompleteProfileFragment` | `0912345678` → `+84…`; gửi lại OTP trước 60 giây bị chặn; mật khẩu ≥ 8 ký tự (chữ + số); xong vào thẳng màn chính | PASS | Số 0912345678 hiển thị +84 912 345 678. Resend: nhãn đếm ngược "Resend in 00:59", file OTP ghi mới + Snackbar "Demo code". Gửi lại sớm bị server chặn (429). Quá 5 OTP/giờ → "Too many requests". Validate tên/mật khẩu OK (trống, `abc123`). Đăng ký xong vào Chats. Lưu ý UX: nhãn đếm ngược vẫn màu xanh như nút bật; sau lỗi 429 nút Resend lại bật, không đếm ngược. | evidence/08-02/TC-8.2.02_*.png |
| TC-8.2.03 | Đăng nhập mật khẩu / OTP, quên mật khẩu, `auth_throttles` | Sai quá ngưỡng bị khóa tạm (`PHONE_DEVICE`, `PHONE`); đăng nhập OTP và `ForgotPassword` → `ResetPassword` chạy đúng | PASS | 5 lần sai → "Wrong phone number or password", lần 6 → "Too many attempts" (khóa PHONE_DEVICE). Đăng nhập mật khẩu OK; đăng nhập OTP OK (Alice); Quên mật khẩu → OTP → đặt lại: mật khẩu cũ bị từ chối, mới đăng nhập được (app tự vào luôn Chats sau khi đặt lại). | evidence/08-02/TC-8.2.03_*.png |

Chi tiết từng bước (điền khi test):

- **TC-8.2.01**
  - [ ] Chưa đăng nhập → về Login
  - [ ] Đã đăng nhập, mở lại → vào thẳng Tin nhắn
- **TC-8.2.02**
  - [ ] Chuẩn hóa E.164
  - [ ] Chặn gửi lại OTP < 60 giây
  - [ ] OTP đúng → `CompleteProfileFragment`
  - [ ] Validate mật khẩu (>= 8, chữ + số)
  - [ ] Hoàn tất hồ sơ → vào màn chính
- **TC-8.2.03**
  - [ ] Sai mật khẩu liên tiếp → bị khóa tạm
  - [ ] Đăng nhập bằng OTP
  - [ ] Quên mật khẩu qua OTP → đặt lại thành công

---

## Phần B — 2FA TOTP, Thử thách bạn bè (F-04) & Quản lý thiết bị

| TC | Nội dung | Kỳ vọng | Kết quả | Ghi chú / Bug | Ảnh |
|---|---|---|---|---|---|
| TC-8.2.04 | Bật/tắt 2FA TOTP, QR `otpauth://`, Backup codes (`TwoFactorFragment`) | QR + secret hiển thị rõ; kích hoạt/tắt thành công; sinh đủ Backup codes | PASS | Bật 2FA: QR + secret hiển thị, kích hoạt bằng TOTP, sinh 8 backup codes. Tắt bằng mật khẩu + TOTP, bật lại thành công (secret và backup codes mới). | evidence/08-02/TC-8.2.04_*.png |
| TC-8.2.05 | Đăng nhập tài khoản 2FA & `FriendStepFragment` (F-04) | TOTP sai báo lỗi; backup code dùng 1 lần, lần 2 bị từ chối; chọn sai bạn báo lỗi, đúng → `COMPLETE`; không vào màn chính nếu chưa xong các bước | PASS (F-04 BLOCKED) | Máy mới hiện nhắc 2FA; TOTP sai báo "The code is incorrect"; TOTP đúng vào Chats. Backup code: dùng lần 1 vào được, dùng lại lần 2 trên thiết bị mới bị từ chối. Máy đã tin cậy không bị hỏi 2FA (đúng thiết kế). F-04 chưa test được: server chỉ hiện bước này khi tài khoản có ≥3 bạn và đủ 12 người mồi, tài khoản test mới và Alice không đạt (đăng nhập OTP thiết bị mới vào thẳng, không có bước F-04). Cần seed thêm dữ liệu bạn bè nếu muốn kiểm. | evidence/08-02/TC-8.2.05_*.png |
| TC-8.2.06 | Quản lý thiết bị & thu hồi phiên từ xa (`DevicesFragment`) | Liệt kê đủ 2 thiết bị, đánh dấu thiết bị hiện tại; thu hồi Thiết bị 2 → nhận `DEVICE_REVOKED` (`auth.revoked` hoặc `401`), tự đăng xuất ngay | PASS | Danh sách có đủ 2 thiết bị, thiết bị hiện tại có nhãn "This device". Thu hồi thiết bị kia (hộp thoại xác nhận): danh sách chỉ còn thiết bị hiện tại, máy bị thu hồi tự về màn Đăng nhập. Ghi chú: emulator bị treo hình ở hộp thoại một lần, phải khởi động lại máy ảo. | evidence/08-02/TC-8.2.06_*.png |

Chi tiết từng bước:

- **TC-8.2.04**
  - [ ] Bật 2FA, hiển thị QR + secret
  - [ ] Quét QR bằng Authenticator, nhập mã 6 số để kích hoạt
  - [ ] Danh sách Backup codes đầy đủ
  - [ ] Tắt 2FA bằng mật khẩu/mã xác thực, bật lại
- **TC-8.2.05**
  - [ ] Đăng xuất rồi đăng nhập lại tài khoản 2FA
  - [ ] TOTP sai → báo lỗi
  - [ ] TOTP đúng → sang bước tiếp
  - [ ] Backup code dùng lần 1 → thành công
  - [ ] Backup code dùng lần 2 → bị từ chối
  - [ ] F-04: chọn sai bạn → báo lỗi
  - [ ] F-04: chọn đúng bạn → đăng nhập thành công
- **TC-8.2.06**
  - [ ] Đăng nhập cùng tài khoản trên Thiết bị 1 và 2
  - [ ] Danh sách hiển thị cả 2, đánh dấu thiết bị hiện tại
  - [ ] Thu hồi Thiết bị 2 từ Thiết bị 1
  - [ ] Thiết bị 2 tự đăng xuất ngay, không xem/gửi được tin mới

---

## Phần C — Hồ sơ, Quyền riêng tư, Đổi mật khẩu, Xóa/Hủy xóa & UI

| TC | Nội dung | Kỳ vọng | Kết quả | Ghi chú / Bug | Ảnh |
|---|---|---|---|---|---|
| TC-8.2.07 | `EditProfileFragment`, avatar, `allowMessagesFromNonContacts`, `ChangePasswordFragment` | Lưu thành công lên Supabase; sai mật khẩu cũ báo lỗi; đổi xong, phiên trên thiết bị khác bị đăng xuất | PASS (avatar chưa test) | Đổi tên hiển thị lưu được và còn sau khi tắt mở app. Bật/tắt "Receive messages from strangers" lưu được, còn sau khi mở lại. Đổi mật khẩu: sai mật khẩu cũ báo "Your current password is incorrect."; đúng mật khẩu cũ đổi thành công, thiết bị còn lại bị đăng xuất. Chưa test đổi avatar vì emulator không có ảnh trong thư viện. | evidence/08-02/TC-8.2.07_*.png |
| TC-8.2.08 | Đăng xuất (`POST /auth/logout`), xóa tài khoản (`DELETE /api/me`), hủy xóa (`POST /api/me/cancel-deletion`) | Đăng xuất sạch phiên; xóa tài khoản khóa phiên ngay (soft-delete, giải phóng SĐT, dọn danh bạ); hủy xóa trong 15 ngày chờ hoạt động nếu UI/API kích hoạt | PASS (1 bug UI) | Đăng xuất (Profile → Log out) về Login. Xóa tài khoản phụ (+84912345676): đăng xuất ngay; đăng nhập lại trong 15 ngày hiện hộp thoại "Your account is scheduled for deletion" (xóa vĩnh viễn 16/12/2026) với nút "Keep my account" → hủy xóa thành công, vào lại Chats. Đã xóa lại tài khoản này để dọn dẹp (đang chờ xóa). BUG: sau khi xóa thành công, hộp thoại "Delete your account?" KHÔNG đóng, nút Delete bị xám, nằm đè lên màn Login (tái hiện 2/2 lần). Nghi do ProfileFragment.confirmDelete() gắn observer vào getViewLifecycleOwner(); app về Login trước nên View bị hủy và dialog.dismiss() không chạy. Chưa xác nhận bằng sửa code. | evidence/08-02/TC-8.2.08_*.png |
| TC-8.2.09 | Việt ↔ English (`LanguageFragment`), Sáng/Tối/Hệ thống (`ThemeFragment`), xoay màn hình | Đổi ngôn ngữ/màu tức thì; không sót chuỗi chưa dịch; Dark mode đọc được; không mất dữ liệu đang nhập khi xoay | PASS (1 lưu ý UI) | Đổi Tiếng Việt ↔ English áp dụng ngay, toàn bộ màn Hồ sơ đã dịch (không sót chuỗi tiếng Anh). Chế độ Tối: nền tối, chữ và công tắc đọc rõ. Xoay ngang: dữ liệu đang nhập ở Đổi mật khẩu giữ nguyên sau khi xoay đi xoay lại. Lưu ý: ở chế độ ngang màn Đổi mật khẩu, ô "Nhập lại mật khẩu" bị nút "Cập nhật mật khẩu" che một phần (cần kiểm tra có cuộn được không). Chưa kiểm xoay ngang ở màn Đăng nhập/2FA/Thiết bị đầy đủ. | evidence/08-02/TC-8.2.09_*.png |

Chi tiết từng bước:

- **TC-8.2.07**
  - [ ] Đổi tên hiển thị
  - [ ] Cập nhật avatar
  - [ ] Bật/tắt nhận tin từ người lạ
  - [ ] Đổi mật khẩu với mật khẩu cũ sai → báo lỗi
  - [ ] Đổi mật khẩu thành công
  - [ ] Thiết bị khác bị đăng xuất sau khi đổi
- **TC-8.2.08**
  - [ ] Đăng xuất → về Login, xóa phiên
  - [ ] Tài khoản phụ: xóa tài khoản → đăng xuất ngay
  - [ ] Kiểm tra giải phóng SĐT / dọn danh bạ
  - [ ] Hủy xóa trong grace period 15 ngày (nếu kích hoạt được)
- **TC-8.2.09**
  - [ ] Đổi Việt ↔ Anh, không sót chuỗi
  - [ ] Đổi Sáng / Tối / Theo hệ thống
  - [ ] Xoay ngang/dọc: Đăng nhập
  - [ ] Xoay ngang/dọc: 2FA
  - [ ] Xoay ngang/dọc: Thiết bị
  - [ ] Xoay ngang/dọc: Hồ sơ
  - [ ] Xoay ngang/dọc: Đổi mật khẩu

---

## Phần D — Dịch tin nhắn offline on-device (Google ML Kit, 1/4 Phase 6)

| TC | Nội dung | Kỳ vọng | Kết quả | Ghi chú / Bug | Ảnh |
|---|---|---|---|---|---|
| TC-8.2.10 | Dịch 2 chiều Anh ↔ Việt, xác nhận tải model qua 4G | Dịch đúng 2 chiều trên thiết bị; hộp thoại xác nhận lưu lượng khi dùng mạng di động và chưa có model (~30MB); thanh tiến trình chờ vô định; **Ẩn bản dịch** thu gọn sạch | PASS (4G chưa test) | Dịch Anh→Việt: hiện "Đang tải gói ngôn ngữ…" + thanh tiến trình, xong hiện "Đã dịch" và bản dịch "Xin chào, hôm nay bạn thế nào? Tôi hy vọng bạn đang làm tốt.". Dịch Việt→Anh chạy được (tin test không dấu nên bản dịch kém chính xác: "Today, you will have to go through it?"). Nút "Ẩn bản dịch" thu gọn đúng phần bản dịch. Hộp thoại xác nhận khi dùng 4G chưa test được vì emulator chỉ có Wi-Fi. | evidence/08-02/TC-8.2.10_*.png |
| TC-8.2.11 | Cache Room khi offline & tự xóa khi tin bị gỡ | Bản dịch xem được khi mất mạng; dịch tin mới được khi model đã tải; bên kia gỡ tin thì bản dịch cũng biến mất | PASS (1 lưu ý) | Tắt Wi-Fi/dữ liệu, tắt hẳn app, mở lại: splash báo chưa kết nối, bấm "Tiếp tục ngoại tuyến" vẫn vào phòng chat (tin nhắn lấy từ Room, banner "Mất kết nối"). Dịch offline chạy được: tin đã dịch trước đó trả bản dịch ngay, tin mới "Good evening…" dịch được offline (model đã tải). Bên gửi Gỡ tin → bên nhận hiện "Tin nhắn đã được gỡ" và bản dịch của tin đó biến mất. Lưu ý: sau khi mở lại app, các bản dịch cũ KHÔNG tự hiện lại trong phòng chat; phải nhấn giữ → Dịch lại mới hiện (lấy từ cache, tức thì). Cần xác nhận với nhóm đây là thiết kế hay lỗi. | evidence/08-02/TC-8.2.11_*.png |

Chi tiết từng bước:

- **TC-8.2.10**
  - [ ] Nhấn giữ tin tiếng Anh → Dịch sang tiếng Việt
  - [ ] Hộp thoại xác nhận khi dùng 4G, chưa có model
  - [ ] Thanh tiến trình + bản dịch dưới bong bóng
  - [ ] Nhấn giữ tin tiếng Việt → Dịch sang tiếng Anh
  - [ ] Nút Ẩn bản dịch
- **TC-8.2.11**
  - [ ] Tắt mạng, thoát và vào lại phòng chat: bản dịch cũ còn
  - [ ] Dịch 1 tin mới khi offline (model đã tải)
  - [ ] Bên kia gỡ tin → bản dịch tương ứng bị xóa

---

## Danh sách bug phát hiện

| ID | TC | Mức độ | Mô tả | Thực tế | Kỳ vọng |
|---|---|---|---|---|---|
| BUG-02-01 | 8.2.08 | Trung bình | Hộp thoại "Delete your account?" không đóng sau khi xóa tài khoản thành công | Dialog nằm đè lên màn Đăng nhập, nút Delete xám; tái hiện 2/2 lần. Nghi `ProfileFragment.confirmDelete()` gắn observer vào `getViewLifecycleOwner()`, app về Login trước nên `dialog.dismiss()` không chạy (chưa xác nhận bằng sửa code) | Dialog tự đóng, chỉ còn màn Đăng nhập |
| BUG-02-02 | 8.2.11 | Trung bình (cần xác nhận thiết kế) | Bản dịch đã lưu không tự hiện lại khi mở lại phòng chat | Sau khi tắt mở app các bản dịch cũ biến mất; phải nhấn giữ → Dịch lại mới hiện (tức thì từ cache) | Theo kế hoạch: vào lại phòng chat vẫn thấy bản dịch đã lưu |
| BUG-02-03 | 8.2.02 | Thấp (UX) | Nhãn đếm ngược Resend vẫn màu xanh như nút đang bật; sau lỗi 429 nút Resend bật lại không đếm ngược | Người dùng khó biết nút đang bị khóa; khi vượt 5 OTP/giờ chỉ có dòng "Too many requests" | Nút xám khi khóa, hiển thị thời gian chờ (server trả `retryAfterSeconds`) |
| BUG-02-04 | 8.2.09 | Thấp (UI) | Chế độ ngang, màn Đổi mật khẩu: ô "Nhập lại mật khẩu" bị nút "Cập nhật mật khẩu" che một phần | Chưa kiểm form có cuộn được không | Form cuộn được hoặc không bị che |
| BUG-02-05 | 8.2.04 | Trung bình (thiếu tính năng) | Không có mục xem/tạo lại mã dự phòng sau khi bật 2FA; mã chỉ hiện một lần lúc kích hoạt | Mất mã thì phải tắt 2FA rồi bật lại | Giống Facebook: màn 2FA có mục "Mã dự phòng" (số mã còn lại, nút tạo bộ mới sau khi nhập lại mật khẩu). **Đã bổ sung** ở nhánh `planning`: `GET /account/2fa` trả thêm `backupCodesRemaining`, thêm `POST /account/2fa/backup-codes`, UI màn Xác thực hai lớp thiết kế lại (thẻ trạng thái, hàng Mã dự phòng, hộp thoại xác nhận, bước 1/2 khi bật, mã dự phòng đổi sang 8 chữ số `1234-5678`). Đã test: sai mật khẩu báo lỗi, đúng thì hiện bộ 8 mã mới, số mã còn lại cập nhật, mã cũ bị từ chối, mã mới đăng nhập được |

Hạn chế khi test: emulator có lúc treo hình (RAM máy chủ thấp khi chạy 2 emulator + Android Studio) và phải khởi động lại; thông tin test lưu ở `backend/otp-local/test-accounts.local.txt` (gitignore).

## Ảnh chụp màn hình

Ghi chú ảnh: các ảnh chụp có hiện khoá bí mật TOTP/mã dự phòng đang dùng hoặc dữ liệu người dùng thật (đăng nhập OTP bằng tài khoản demo) đã được giữ ngoài git, không đưa vào repo.

Lưu tại `.planning/phases/08-testing-quality-release-packaging/reports/evidence/08-02/`, đặt tên theo mẫu `TC-8.2.XX_<mô-tả>.png`. Cần có:

- [ ] Auth (Splash, Đăng ký, Đăng nhập, Quên mật khẩu)
- [ ] 2FA: QR, Backup codes, F-04
- [ ] Danh sách Thiết bị (trước/sau thu hồi)
- [ ] Dark / Light
- [ ] EN / VI
- [ ] Xoay ngang
- [ ] Dịch ML Kit (2 chiều, ẩn bản dịch, offline)

## Kết luận

- Tổng: 11 PASS / 0 FAIL / 0 BLOCKED (kèm 4 lỗi/lưu ý ở trên).
- Chưa kiểm được: bước F-04 (tài khoản cần ≥3 bạn và đủ 12 người mồi, cần seed dữ liệu), đổi avatar (emulator không có ảnh), hộp thoại xác nhận khi dịch qua 4G (emulator chỉ có Wi-Fi).
- Dữ liệu test đã tạo trên Supabase dùng chung: tài khoản `+84912345677` (2FA đang bật), `+84912345675`, và `+84912345676` đang ở trạng thái chờ xóa 15 ngày. Nên dọn sau khi nghiệm thu.
- Đề xuất: sửa BUG-02-01 trước; xác nhận thiết kế với nhóm cho BUG-02-02.
