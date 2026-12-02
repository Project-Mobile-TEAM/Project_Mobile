# Báo cáo kiểm thử Plan 08-02 — TV2 (lượt chạy lại 02/12/2026)

Kết quả từng ca `TC-8.2.01` đến `TC-8.2.11`, danh sách lỗi và phần đã chạy bổ sung. Ảnh chụp màn hình nằm ở `evidence/08-02/retest-2026-12-02/` (52 ảnh); thư mục `evidence/08-02/` còn ảnh của lượt đầu 01/12. Báo cáo này thay thế bản lượt đầu (xem lịch sử git).

Mã nguồn: `main` @ `bdb3f20` kèm các sửa lỗi chưa merge (cuộc gọi, mất mật khẩu khi xoay ở màn 2FA, hộp thoại kẹt). APK Debug `-PuseFakeData=false`, **một** emulator `Medium_Phone_API_37.0` (Android 17), backend Spring Boot `localhost:8080` nối Supabase `V9`. Tài khoản test mới `+84912345673`.

## Test tự động

| Bộ test | Kết quả |
|---|---|
| Android `testDebugUnitTest -PuseFakeData=false` | **290 / 290 PASS** |
| Backend `mvnw test` (33 lớp test chạy hôm nay) | **335 / 335 PASS** |

## Test trên app

| Ca | Kết quả | Quan sát |
|---|---|---|
| TC-8.2.01 | PASS | Chưa đăng nhập: Splash → Login (mở 2 lần). Đã đăng nhập, tắt hẳn rồi mở lại: vào thẳng Chats |
| TC-8.2.02 | PASS | `0912345673` hiện `+84 912 345 673`; Resend khóa và đếm ngược "Resend in 00:37"; bấm Resend trong lúc đếm không gửi OTP mới; OTP đúng sang Complete profile; trống và `abc123` báo lỗi; tạo xong vào Chats |
| TC-8.2.03 | PASS | Sai mật khẩu 5 lần rồi lần 6 "Too many attempts"; đăng nhập mật khẩu và OTP đạt; Quên mật khẩu → OTP → Reset đạt, mật khẩu cũ bị từ chối, mật khẩu mới vào được |
| TC-8.2.04 | PASS | Bật 2FA (QR đã **giải mã bằng ZXing từ ảnh chụp màn hình**: `otpauth://totp/UTEChat:%2B84912345673?secret=…&issuer=UTEChat`, secret trong QR trùng khoá hiển thị dưới QR; khoá, không còn nút mở ứng dụng xác thực), mã dự phòng dạng số `1234-5678`, "8 of 8 codes left"; tạo mã mới: sai mật khẩu báo lỗi, đúng ra bộ mới; tắt bằng hộp thoại (mật khẩu + TOTP) rồi bật lại đều đạt |
| TC-8.2.05 | PASS | Thiết bị mới hiện nhắc 2FA; TOTP sai "The code is incorrect"; TOTP đúng vào được; mã dự phòng dùng lần 1 vào được, lần 2 trên thiết bị mới bị từ chối. **F-04 (chạy bổ sung):** tạo 3 tài khoản bạn rồi kết bạn với `+84912345673`; sau TOTP, thiết bị mới hiện màn "Verify it's you" với 15 người (3 bạn + 12 người mồi) và đồng hồ "Expires in 01:50"; chọn sai 3 người báo "That is not right. 2 attempts left, here is a new set." và đổi bộ mới; chọn đúng 3 bạn thì vào được |
| TC-8.2.06 | PASS | Màn Devices liệt kê các phiên, thiết bị hiện tại có nhãn "This device"; thu hồi phiên "API second device" thì biến khỏi danh sách và token của phiên đó không còn dùng được (API trả 400). Lưu ý: các phiên cũ của những lần test trước vẫn còn trong danh sách |
| TC-8.2.07 | PASS (avatar FAIL) | Đổi tên, bật/tắt nhận tin người lạ lưu được và còn sau khi mở lại; đổi mật khẩu: sai mật khẩu cũ báo lỗi, đúng thì thành công. **Đổi ảnh: chỉ hiện "Changing your photo is coming soon."**, app chưa có chức năng |
| TC-8.2.08 | PASS | Đăng xuất về Login. Xóa tài khoản: hộp thoại **đóng** và về Login (đã sửa lỗi kẹt); đăng nhập lại (thiết bị bị coi là mới nên hỏi 2FA) thì hiện "Your account is scheduled for deletion", **Keep my account** khôi phục về Chats |
| TC-8.2.09 | PASS | Việt ↔ Anh áp dụng ngay, Sáng/Tối/Hệ thống đạt; gõ mật khẩu ở màn Đổi mật khẩu rồi xoay ngang/dọc vẫn giữ nguyên (lỗi mất mật khẩu ở màn 2FA đã sửa) |
| TC-8.2.10 | PASS | EN→VI "Chào buổi sáng. Hôm nay bạn thế nào?"; VI→EN chạy (câu test không dấu nên bản dịch kém); nút Ẩn bản dịch thu gọn. **4G (chạy bổ sung):** tắt Wi-Fi, bật dữ liệu di động (mạng mặc định MOBILE) rồi dịch lần đầu thì hiện hộp thoại "Download language pack (~30MB) over mobile data?"; bấm Cancel thì không tải và không dịch; bấm Download thì hiện "Downloading language pack…" rồi ra bản dịch "Chào buổi sáng, hẹn gặp bạn ở trường ngày hôm nay." |
| TC-8.2.11 | PASS | Tắt Wi-Fi và dữ liệu, tắt hẳn app, mở lại, "Continue offline" vẫn vào phòng chat; dịch lại tin cũ và dịch tin mới đều chạy offline; thu hồi tin thì hiện "Message recalled" và bản dịch của tin đó biến mất. Lưu ý: bản dịch cũ không tự hiện lại khi mở lại phòng, phải nhấn giữ → Dịch lại |

## Lỗi và lưu ý

1. **Đổi ảnh đại diện chưa có trong app** (TC-8.2.07 phần avatar). Backend đã hỗ trợ `avatarMediaUrl`.
2. **Kết nối từ backend tới Supabase không ổn định.** Khoảng 6 đến 8 phút sau mỗi lần khởi động backend, Hikari không tạo được kết nối mới ("Connect timed out", "This connection has been closed"); khởi động lại backend thì hết. TCP tới cả 3 IP của pooler đều thông, nên nghi pooler dùng chung bị nghẽn. Trong lúc đó:
   - request lỗi 500 và `GET /account/2fa` trả 401;
   - **app bị đăng xuất** (coi là phiên hết hạn) và hiện "Something went wrong". Nên để backend trả 503 cho lỗi hạ tầng thay vì 401, để không buộc người dùng đăng nhập lại.
3. Hộp thoại ở màn Hồ sơ và màn 2FA kẹt đè lên màn Đăng nhập khi phiên bị mất lúc hộp thoại đang mở: **đã sửa** (đóng hộp thoại ở `onDestroyView`). Hộp thoại Xóa tài khoản đã kiểm lại đạt; hai hộp thoại ở màn 2FA có cùng sửa đổi nhưng chưa tái hiện được tình huống kẹt sau khi sửa.
4. Gõ liên tiếp ngay sau khi mở app trên emulator vừa khởi động có lúc làm hộp thoại ANR hiện ra; thêm khoảng nghỉ thì hết (có thể chỉ do emulator chậm).
5. Các phiên cũ không tự dọn khỏi danh sách thiết bị.

## Chạy bổ sung ngày 02/12 (phần trước đó chưa test được)

- **F-04:** đạt (xem TC-8.2.05). Để test phải tạo thêm 3 tài khoản `+84912345670/71/72` và kết bạn với `+84912345673` trong DB dùng chung.
- **Hộp thoại xác nhận khi dùng 4G:** đạt (xem TC-8.2.10).
- **Nội dung QR của 2FA:** đạt (xem TC-8.2.04). Không thể quét bằng ứng dụng xác thực thật trên emulator, nên đối chiếu bằng cách giải mã QR.
- **Hộp thoại không kẹt khi mất phiên:** đạt. Mở hộp thoại Tắt 2FA, thu hồi phiên của emulator từ một phiên khác qua API thì app tự về Login và hộp thoại đã được đóng, không còn đè lên màn Đăng nhập.

## Vẫn chưa kiểm được
- **Đổi ảnh đại diện:** app chưa có chức năng (bấm Change photo chỉ hiện "coming soon"), nên không có gì để kiểm. Backend đã hỗ trợ `avatarMediaUrl`.
- Ảnh minh chứng của F-04, QR và mã dự phòng không đưa vào thư mục vì có khoá TOTP, mã dự phòng hoặc tên người dùng thật.
