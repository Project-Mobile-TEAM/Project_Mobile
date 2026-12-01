# Báo cáo kiểm thử chức năng Plan 08-01 (TV1 — Nền tảng, Phase 7 & Notifications/Muted/Sync)

- **Ngày thực hiện:** 2026-12-01
- **Nhánh kiểm thử:** `test/phase-8-01-tv1` (tách từ `main` tại commit `bdb3f20`)
- **Môi trường:** Backend Spring Boot 3.3.5 (`localhost:8080`, profile `dev`, PostgreSQL Supabase V9) + Android Emulator `Medium Phone API 37.0` (`-PuseFakeData=false`)
- **Cặp tài khoản kiểm thử:**
  - **Máy A (Emulator):** Bob Trần (`+84902222222`, `22222222-2222-2222-2222-222222222222`)
  - **Máy B (API thật qua Backend):** Charlie Lê (`+84903333333`, `33333333-3333-3333-3333-333333333333`)
  - **Hội thoại 1-1 Bob ↔ Charlie:** `1fc90913-e957-43be-bab7-2c085e3d8789`

---

## Bảng tổng hợp kết quả (`TC-8.1.01` → `TC-8.1.12`)

| Mã TC | Nội dung | Trạng thái | Ghi chú / Ảnh chứng minh |
| :--- | :--- | :---: | :--- |
| **TC-8.1.01** | Supabase V9, RLS, Health Readiness & Room v4 | **PASS** | `/api/health` & `/api/health/ready` 200; Flyway `V1,V3..V9` ok; 5 bảng Phase 7 bật RLS; `ute_daily` (6) & `ute_campus` (6); Room v4 mở không crash (`01-tc8101-room-v4-ready.png`) |
| **TC-8.1.02** | Bottom Nav 3 tab, xoay màn hình & Cô lập phiên (A → B) | **IN PROGRESS** | Đã PASS 3 tab + xoay ngang/dọc (`02..04-tc8102-*.png`); sẽ chốt vế đổi tài khoản sau khi tích đủ cache/notification/reaction của Bob |
| **TC-8.1.03** | Gỡ tin nhắn trong 24h & Thu hồi tệp Media | **PASS** | Gỡ tin chữ `id=170` (`Test go tin 0801`) & ảnh `id=171`: cả Bob & Charlie nhận `recalledAt`, mất `text`/`mediaUrl`; preview đổi thành `Message recalled`; FTS4 trả `No messages found` (`05..07-tc8103-*.png`) |
| **TC-8.1.04** | Ràng buộc quyền & giới hạn 24h khi gỡ tin | **PASS** | Nhấn giữ tin người khác (`id=169` của Charlie) không hiện nút Recall, chỉ có Delete for me |
| **TC-8.1.05** | Xóa tin nhắn ở phía bạn | **PASS** | Bob xóa phía mình tin `id=169`: biến mất trên Bob (`05-tc8103-recalled-room.png`), API phía Charlie vẫn còn nguyên `"Tin cua Charlie de test 08-01"` |
| **TC-8.1.06** | Thả/đổi/bỏ 6 emoji & ReactionDetailsBottomSheet | **PASS** | Thả/đổi emoji trên tin `id=172`; `ReactionDetailsBottomSheet` hiển thị `All (2)`, `❤️ (1)` (`Charlie Lê`), `😂 (1)` (`You`) (`09-tc8106-reaction-details.png`) |
| **TC-8.1.07** | Dòng báo cảm xúc chưa xem ở danh sách chat (`❤️ Tên`) | **PASS** | Khi Bob ở ngoài phòng, hiện `❤️ Charlie Lê` + Notification (`08-tc8107-unseen-reaction-badge.png`); sau khi mở phòng và quay ra tự ẩn (`10-tc8107-reaction-badge-cleared.png`) |
| **TC-8.1.08** | Cửa hàng Sticker & Đồng bộ theo tài khoản | **PASS** | Mặc định có `ute_daily` (6 sticker); cài `ute_campus` (`POST .../install` 204, cache 6 ảnh PNG) và gỡ bộ (`DELETE .../install` 204) đồng bộ qua server |
| **TC-8.1.09** | Bong bóng Sticker, lịch sử sau gỡ bộ & gửi Offline | **PASS** | Gửi sticker `Chạy deadline` (`ute_campus`, `id=173`), gỡ bộ `ute_campus` nhưng sticker cũ vẫn hiện; gửi offline `Xin chào` (`ute_daily`, `id=174`) + `Hhh` (`id=175`) tự xả sang `Sent` khi Wi-Fi đạt `VALIDATED` (`11..12-tc8109-*.png`) |
| **TC-8.1.10** | Notification 2 kênh & lọc theo ngữ cảnh phòng chat | **PASS** | Đúng 2 kênh `messages` & `calls`; ở ngoài phòng hiện Notification (`08-tc8107-unseen-reaction-badge.png`); đang mở phòng (`id=176`) không bắn trùng (0 notif); tin gỡ lúc offline (`id=177`) không lộ nội dung (`13-tc8110-tc8112-sync-and-notif.png`) |
| **TC-8.1.11** | Tắt/Bật thông báo theo từng hội thoại (`muted`) | **PASS** | Bật Mute cho `Nhóm Đồ Án Mobile UTEChat`: Charlie gửi tin `id=180`, danh sách hiện preview + badge đỏ + icon mute nhưng **0 Notification** bắn ra (`14-tc8111-muted-no-notif.png`). *Minor UX note: icon mute đang dùng hình chuông chưa có gạch chéo.* |
| **TC-8.1.12** | Đồng bộ bù `/api/sync` & WorkManager nền (`SyncWorker`) | **PASS** | Xuống nền + tắt mạng, Charlie gửi 3 sự kiện (`id=177` recalled, `id=178` text, `id=179` sticker `OK luôn`), bật mạng lại đồng bộ bù đủ 100% không sót (`13-tc8110-tc8112-sync-and-notif.png`) |

---

## Nhật ký chi tiết

### Phần A — Nền tảng Phase 1–2 & Cô lập phiên
- **TC-8.1.01 (PASS):**
  - `GET /api/health` → `200 {"status":"UP"}`
  - `GET /api/health/ready` → `200 {"status":"UP","database":"CONNECTED"}`
  - `flyway_schema_history`: `V1, V3, V4, V5, V6, V7, V8, V9` đều `success=true`.
  - RLS (`relrowsecurity=true`): `message_deletions`, `message_reactions`, `sticker_packs`, `stickers`, `user_sticker_packs`.
  - Sticker seed: `ute_daily` (`is_default=true`, 6 stickers), `ute_campus` (`is_default=false`, 6 stickers).
  - App Android mở thẳng lên danh sách chat với Room v4, không crash (`01-tc8101-room-v4-ready.png`).
- **TC-8.1.02 (Part 1 PASS — 3 tab & xoay màn hình):**
  - Chuyển mượt giữa `Chats`, `Friends`, `Profile` (`02-tc8102-tab-friends.png`, `03-tc8102-tab-profile.png`).
  - Xoay ngang/dọc không crash, PID giữ nguyên (`04-tc8102-landscape.png`).
