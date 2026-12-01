# Báo cáo kiểm thử chức năng Plan 08-01 (TV1 — Nền tảng, Phase 7 & Notifications/Muted/Sync)

- **Ngày thực hiện:** 2026-12-01
- **Nhánh kiểm thử:** `test/phase-8-01-tv1` (tách từ `main` tại commit `bdb3f20`)
- **Môi trường:** Backend Spring Boot 3.3.5 (`localhost:8080`, profile `dev`, PostgreSQL Supabase V9) + Android Emulator `Medium Phone API 37.0` (`-PuseFakeData=false`)
- **Phương pháp:** 1 máy ảo Android đóng vai **Máy A** (**Bob Trần** `+84902222222`, sau chuyển sang **David Phạm** `+84904444444` cho bài cô lập phiên) kết hợp gọi API thật phía Backend bằng JWT của **Máy B** (**Charlie Lê** `+84903333333`).
- **Kết quả tổng thể:** **12/12 PASS** (0 lỗi chức năng chặn, 1 góp ý nhỏ về icon Mute).

---

## Bảng tổng hợp kết quả (`TC-8.1.01` → `TC-8.1.12`)

| Mã TC | Nội dung | Trạng thái | Bằng chứng & Ghi chú |
| :--- | :--- | :---: | :--- |
| **TC-8.1.01** | Supabase V9, RLS, Health Readiness & Room v4 | **PASS** | `/api/health` & `/api/health/ready` 200; Flyway `V1,V3..V9` ok; 5 bảng Phase 7 bật RLS; `ute_daily` (6) & `ute_campus` (6); Room v4 mở không crash (`01-tc8101-room-v4-ready.png`) |
| **TC-8.1.02** | Bottom Nav 3 tab, xoay màn hình & Cô lập phiên (A → B) | **PASS** | 3 tab + xoay ngang/dọc mượt (`02..04-tc8102-*.png`); đăng xuất Bob → đăng nhập David: 0 notif cũ, `cache/media_cache` trống, `files/stickers` trống, `utechat_reaction_seen.xml` rỗng (65B), danh sách David sạch (`15-tc8102-david-session-isolated.png`) |
| **TC-8.1.03** | Gỡ tin nhắn trong 24h & Thu hồi tệp Media | **PASS** | Gỡ tin chữ `id=170` (`Test go tin 0801`) & ảnh `id=171`: cả Bob & Charlie nhận `recalledAt`, mất `text`/`mediaUrl`; preview đổi thành `Message recalled`; FTS4 trả `No messages found` (`05..07-tc8103-*.png`) |
| **TC-8.1.04** | Ràng buộc quyền & giới hạn 24h khi gỡ tin | **PASS** | Nhấn giữ tin người khác (`id=169` của Charlie) không hiện nút Recall, chỉ có Delete for me |
| **TC-8.1.05** | Xóa tin nhắn ở phía bạn | **PASS** | Bob xóa phía mình tin `id=169`: biến mất trên Bob (`05-tc8103-recalled-room.png`), API phía Charlie vẫn còn nguyên `"Tin cua Charlie de test 08-01"` |
| **TC-8.1.06** | Thả/đổi/bỏ 6 emoji & `ReactionDetailsBottomSheet` | **PASS** | Thả/đổi emoji trên tin `id=172`; `ReactionDetailsBottomSheet` hiển thị `All (2)`, `❤️ (1)` (`Charlie Lê`), `😂 (1)` (`You`) (`09-tc8106-reaction-details.png`) |
| **TC-8.1.07** | Dòng báo cảm xúc chưa xem ở danh sách chat (`❤️ Tên`) | **PASS** | Khi Bob ở ngoài phòng, hiện `❤️ Charlie Lê` + Notification (`08-tc8107-unseen-reaction-badge.png`); sau khi mở phòng và quay ra tự ẩn (`10-tc8107-reaction-badge-cleared.png`) |
| **TC-8.1.08** | Cửa hàng Sticker & Đồng bộ theo tài khoản | **PASS** | Mặc định có `ute_daily` (6 sticker); cài `ute_campus` (`POST .../install` 204, cache 6 ảnh PNG) và gỡ bộ (`DELETE .../install` 204) đồng bộ qua server |
| **TC-8.1.09** | Bong bóng Sticker, lịch sử sau gỡ bộ & gửi Offline | **PASS** | Gửi sticker `Chạy deadline` (`ute_campus`, `id=173`), gỡ bộ `ute_campus` nhưng sticker cũ vẫn hiện; gửi offline `Xin chào` (`ute_daily`, `id=174`) + `Hhh` (`id=175`) tự xả sang `Sent` khi Wi-Fi đạt `VALIDATED` (`11..12-tc8109-*.png`) |
| **TC-8.1.10** | Notification 2 kênh & lọc theo ngữ cảnh phòng chat | **PASS** | Đúng 2 kênh `messages` & `calls`; ở ngoài phòng hiện Notification (`08-tc8107-unseen-reaction-badge.png`); đang mở phòng (`id=176`) không bắn trùng (0 notif); tin gỡ lúc offline (`id=177`) không lộ nội dung (`13-tc8110-tc8112-sync-and-notif.png`) |
| **TC-8.1.11** | Tắt/Bật thông báo theo từng hội thoại (`muted`) | **PASS** | Bật Mute cho `Nhóm Đồ Án Mobile UTEChat`: Charlie gửi tin `id=180`, danh sách hiện preview + badge đỏ + icon mute nhưng **0 Notification** bắn ra (`14-tc8111-muted-no-notif.png`). *Minor UX note bên dưới.* |
| **TC-8.1.12** | Đồng bộ bù `/api/sync` & WorkManager nền (`SyncWorker`) | **PASS** | Xuống nền + tắt mạng, Charlie gửi 3 sự kiện (`id=177` recalled, `id=178` text, `id=179` sticker `OK luôn`), bật mạng lại đồng bộ bù đủ 100% không sót (`13-tc8110-tc8112-sync-and-notif.png`) |

---

## Ghi nhận & Góp ý nhỏ (không chặn phát hành)

1. **Minor UX (`TC-8.1.11`):** Khi bật tắt thông báo (`Mute`) cho hội thoại, biểu tượng hiển thị ngoài danh sách chat hiện đang là hình chiếc chuông thường thay vì chiếc chuông có gạch chéo (`notifications_off`). Chức năng chặn thông báo vẫn hoạt động chính xác 100%.
2. **Lưu ý môi trường Emulator (`TC-8.1.09`):** Trên Android Emulator khi Wi-Fi báo dấu `!` (chưa qua captive portal check nên thiếu `NET_CAPABILITY_VALIDATED`), `WorkManager` (`NetworkType.CONNECTED`) giữ hàng đợi `SendMessageWorker` theo đúng thiết kế Android. Sau khi tắt kiểm tra captive portal trên máy ảo (`adb shell settings put global captive_portal_mode 0`) và bật lại Wi-Fi, toàn bộ hàng đợi offline (`id=173, 174, 175`) tự xả sang `Sent` tức thì.

---

## Danh sách ảnh chụp màn hình đính kèm (`docs/reports/08-01-tv1/screenshots/`)
1. `01-tc8101-room-v4-ready.png` — Khởi chạy app Room v4 sạch, WebSocket kết nối thành công.
2. `02-tc8102-tab-friends.png` — Tab Friends (Bottom Navigation).
3. `03-tc8102-tab-profile.png` — Tab Profile (Bottom Navigation).
4. `04-tc8102-landscape.png` — Xoay màn hình ngang không crash.
5. `05-tc8103-recalled-room.png` — Tin chữ & ảnh sau khi gỡ (`Message recalled`) và tin Charlie đã xóa phía Bob.
6. `06-tc8103-recalled-preview.png` — Preview ngoài danh sách chat cập nhật thành `Message recalled`.
7. `07-tc8103-fts-empty-after-recall.png` — Tìm kiếm FTS4 `"Test go tin 0801"` trả `No messages found`.
8. `08-tc8107-unseen-reaction-badge.png` — Dòng báo cảm xúc chưa xem `❤️ Charlie Lê` + Notification `Reacted ❤️ to a message`.
9. `09-tc8106-reaction-details.png` — `ReactionDetailsBottomSheet` hiển thị `All (2)`, `❤️ (1)`, `😂 (1)`.
10. `10-tc8107-reaction-badge-cleared.png` — Dòng báo cảm xúc chưa xem tự ẩn sau khi vào phòng chat.
11. `11-tc8109-sticker-check.png` — Sticker `Chạy deadline` (`ute_campus`), `Xin chào` (`ute_daily`) và tin `Hhh` lúc chờ mạng.
12. `12-tc8109-stickers-flushed.png` — Sticker sau khi gỡ bộ `ute_campus` vẫn hiển thị đầy đủ; hàng đợi offline tự xả sang `Sent`.
13. `13-tc8110-tc8112-sync-and-notif.png` — Đồng bộ bù `/api/sync` sau offline: `Message recalled`, `Tin dong bo bu 08-01`, sticker `OK luôn`.
14. `14-tc8111-muted-no-notif.png` — Nhóm đang Mute nhận tin mới `id=180`, không bắn Notification.
15. `15-tc8102-david-session-isolated.png` — Chuyển sang tài khoản David Phạm: sạch hoàn toàn dữ liệu Room/cache/notif của Bob.
