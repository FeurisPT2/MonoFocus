# Kiến trúc & Kế hoạch Triển khai — MonoFocus

> **Mục tiêu:** Xây dựng ứng dụng Android **MonoFocus** (Kotlin + Jetpack Compose Material 3) chặn triệt để **YouTube Shorts**, **TikTok (App + Web + DNS)** và **Facebook Reels**, phân phối dưới dạng **1 APK Hybrid** (chạy được cả **Non-root** lẫn **Root/LSPosed**) kèm **Magisk / KernelSU Module ZIP**.

---

## 1. Tổng quan Kiến trúc Hybrid Đa Tầng

MonoFocus tách biệt rõ **Policy Engine (Quyết định chặn)** và **Enforcement Engines (Cơ chế thực thi)** để cùng một bộ cấu hình & lịch trình có thể vận hành trơn tru ở cả chế độ Non-root và Root mà không trùng lặp logic.

```mermaid
flowchart TD
    UI["Jetpack Compose UI (Material 3)\nHome · Targets · Schedule · Stats · Root Setup"]
    Policy["Core Policy & Schedule Engine\n(BlockPolicyEvaluator · DomainMatcher · UrlMatcher)"]
    Storage["Config & Stats Layer\nDataStore · Room DB · XSharedPreferences · Root Bridge"]

    UI --> Policy
    UI --> Storage
    Policy --> Storage

    subgraph NonRoot["Lớp 1: Non-Root (Mọi máy Android 8.0+)"]
        A11y["AccessibilityService\n· Đá khỏi YT Shorts & FB Reels\n· Chặn mở app TikTok\n· Chặn URL trên trình duyệt"]
        VPN["Local DNS-Filter VpnService\n· Chỉ bắt gói DNS UDP/53\n· Trả NXDOMAIN cho domain TikTok\n· Không proxy traffic thường"]
    end

    subgraph Root["Lớp 2: Root / LSPosed / Magisk-KSU (Chặn sâu)"]
        LSP["LSPosed Module (nhúng trong APK)\n· Hook YT/FB: ẩn tab & chặn player Shorts/Reels\n· Hook TikTok: chặn ngay từ onCreate"]
        Shell["Root Shell Helper (su)\n· Tùy chọn pm suspend TikTok\n· Đồng bộ cấu hình module"]
        Magisk["Magisk / KernelSU Module (ZIP)\n· Systemless hosts chặn domain TikTok\n· Không chiếm slot VPN hệ thống"]
    end

    Storage --> A11y
    Storage --> VPN
    Storage --> LSP
    Storage --> Shell
    Shell --> Magisk
```

---

## 2. Cơ chế Chặn chi tiết theo từng Nền tảng

| Nền tảng | Non-Root (Accessibility + DNS VPN) | Root / LSPosed + Magisk/KSU |
| :--- | :--- | :--- |
| **TikTok**<br>(`com.ss.android.ugc.trill` VN/Asia,<br>`com.zhiliaoapp.musically` Global,<br>bản Lite `*.go`, tùy chọn Douyin) | 1. **AccessibilityService**: phát hiện cửa sổ TikTok -> đá về Home ngay lập tức (kèm màn hình nhắc tập trung tùy chọn).<br>2. **Browser URL Blocker**: quét thanh địa chỉ các trình duyệt phổ biến (Chrome, Brave, Edge, Firefox, Samsung Internet, Cốc Cốc, Opera...) -> chặn `tiktok.com`, `vt.tiktok.com`, `vm.tiktok.com`.<br>3. **Local DNS VPN**: trả `NXDOMAIN` cho toàn bộ domain cốt lõi & CDN của TikTok (`tiktok.com`, `tiktokv.com`, `tiktokcdn.com`, `byteoversea.com`, `ibytedtos.com`, `musical.ly`, `ttwstatic.com`...). | 1. **LSPosed Hook**: hook `Application/Activity.onCreate` -> `finishAffinity()` trước khi kịp render.<br>2. **Root Suspend (tùy chọn)**: chạy `pm suspend` để đóng băng app TikTok hoàn toàn (không chạy nền, không thông báo; tự `unsuspend` khi hết lịch trình).<br>3. **Magisk/KSU Hosts**: chặn DNS toàn hệ thống qua `/system/etc/hosts`, giúp người dùng vẫn rảnh slot VPN (dùng cùng WireGuard/1.1.1.1). |
| **YouTube Shorts**<br>(`com.google.android.youtube`,<br>hỗ trợ thêm ReVanced) | 1. **AccessibilityService**: nhận diện màn hình Shorts qua tổ hợp heuristic (resource IDs `reel_recycler`, `reel_watch_player`, `shorts_player_view`, trạng thái tab `"Shorts"` đang chọn) -> ưu tiên chuyển về tab Home hoặc `GLOBAL_ACTION_BACK` có debounce chống lặp.<br>2. **Browser URL Blocker**: chặn `youtube.com/shorts/*` và `m.youtube.com/shorts/*`. | 1. **LSPosed Hook**: chặn deep-link & intent mở `/shorts/`.<br>2. Ẩn nút tab Shorts và các view container mang resource name đặc trưng (`reel_`, `shorts_`) một cách an toàn (bọc `runCatching`, tra cứu resource name động để chống vỡ khi YouTube cập nhật). |
| **Facebook Reels**<br>(`com.facebook.katana`,<br>`com.facebook.lite`) | 1. **AccessibilityService**: nhận diện màn hình Reels viewer (`reels_viewer`, `fb_shorts`, nút/tab `"Reels"` đang active trên full-screen player) -> tự động `GLOBAL_ACTION_BACK` có cooldown an toàn.<br>2. **Browser URL Blocker**: chặn `facebook.com/reel*`, `m.facebook.com/reel*`, `fb.watch/*`. | 1. **LSPosed Hook**: chặn `Activity`/`Fragment` và `Intent` thuộc luồng `FbShorts` / `Reels` ngay khi khởi tạo.<br>2. Ẩn mục/tab Reels trên giao diện điều hướng Facebook. |

> [!NOTE]
> **Cơ chế đồng bộ giữa App chính và LSPosed / Magisk:**
> - **LSPosed**: dùng `XSharedPreferences` với `xposedsharedprefs="true"` (chuẩn LSPosed API 93+), đọc cấu hình mới nhất theo thời gian thực mà **không cần khởi động lại máy** sau khi bật/tắt nền tảng hay đổi lịch trình.
> - **Thống kê từ LSPosed**: gửi sự kiện chặn về `MonoFocus` thông qua `ContentProvider` / Broadcast cục bộ bất đồng bộ để thống kê trong Room DB luôn chính xác cho cả chế độ Root và Non-root.
> - **Magisk/KSU**: đồng bộ file `/data/adb/monofocus/config.env` qua `su` để bật/tắt blocklist hosts theo lịch trình.

---

## 3. Tính năng Thống kê & Lịch trình

### 3.1. Lịch trình (Schedule Engine)
- **Chế độ hoạt động linh hoạt:**
  - *Luôn chặn (24/7)* — mặc định cho từng nền tảng.
  - *Theo lịch trình* — hỗ trợ nhiều khung giờ (ví dụ: *Giờ làm việc 08:00–17:30 T2–T6*, *Chặn đêm 22:00–07:00* có xử lý chuẩn khoảng thời gian vắt qua nửa đêm).
  - Mỗi quy tắc lịch trình cho phép chọn: tên quy tắc, giờ bắt đầu/kết thúc, các thứ trong tuần, và các nền tảng áp dụng (YT Shorts / FB Reels / TikTok).
- **Đảm bảo chính xác kể cả khi Doze mode:**
  - `AlarmManager` lên lịch chuyển trạng thái (tự bật/tắt DNS VPN và `pm suspend`/`unsuspend` khi tới mốc giờ).
  - Đồng thời cả `AccessibilityService` lẫn `LSPosed Hook` đều tự kiểm tra `ScheduleEvaluator.isBlockedNow(target, now)` tại thời điểm chặn nên không bao giờ bị trễ.

### 3.2. Thống kê (Stats & Insights)
- **Lưu trữ (Room DB):** bảng `block_events` (`id`, `timestamp`, `target`, `mechanism`, `packageName`).
- **Hiển thị trên UI:**
  - Tổng số lần chặn **Hôm nay / 7 ngày / Toàn thời gian**.
  - Phân tách theo nền tảng (**YouTube Shorts**, **TikTok**, **Facebook Reels**) và cơ chế (**Accessibility**, **DNS VPN**, **LSPosed**, **Root**).
  - Biểu đồ cột 7 ngày tối giản vẽ trực tiếp bằng **Jetpack Compose Canvas** (nhẹ, không kéo thêm dependency biểu đồ nặng).
  - Ước tính thời gian tập trung đã tiết kiệm được.

---

## 4. Thiết kế Giao diện (MonoFocus Design Direction)

- **Phong cách:** Tối giản, độ tương phản cao theo tinh thần *MonoFocus* — bảng màu đơn sắc (OLED Black / Off-White) kết hợp 1 màu nhấn trạng thái (Emerald/Slate cho trạng thái bảo vệ hoạt động, Amber cho cảnh báo quyền chưa cấp).
- **Cấu trúc 4 màn hình (Navigation Bar gọn gàng):**
  1. **Focus (Home):** Nút gạt tổng thể, trạng thái bảo vệ hiện tại (Non-root / Root + LSPosed / Magisk), thẻ bật/tắt nhanh cho YT Shorts, TikTok, FB Reels, tóm tắt số lần chặn hôm nay.
  2. **Schedule:** Danh sách khung giờ chặn, tạo/sửa/xóa lịch trình, chọn thứ & nền tảng.
  3. **Stats:** Số liệu tổng quan, biểu đồ 7 ngày, phân bổ theo nền tảng và nhật ký các lần chặn gần nhất.
  4. **Engine (Setup & Root):** Hướng dẫn kích hoạt Accessibility & DNS VPN một chạm; tự động kiểm tra trạng thái Root (`su`), LSPosed module active, và trạng thái Magisk/KernelSU module; tùy chọn `pm suspend` TikTok & xuất/kiểm tra log chẩn đoán.

---

## 5. Cấu trúc Dự án & Tech Stack

- **Ngôn ngữ & Build:** Kotlin 2.0+, Gradle Kotlin DSL (Version Catalog `libs.versions.toml`), AGP 8.7+, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, Java 17/21 bytecode target.
- **Thư viện cốt lõi:** Jetpack Compose + Material 3, Navigation Compose, Room, Preferences DataStore, Coroutines/Flow, `de.robv.android.xposed:api:82` (`compileOnly`).

```text
MonoFocus/
├── gradle/
│   └── libs.versions.toml            # Quản lý tập trung phiên bản dependency
├── settings.gradle.kts
├── build.gradle.kts
├── core/
│   ├── model/                        # BlockTarget, BlockMechanism, ScheduleRule, BlockEvent, EngineStatus
│   ├── policy/                       # Pure Kotlin: ScheduleEvaluator, DomainMatcher, UrlMatcher, DnsPacketCodec
│   └── data/                         # Room DB, DataStore Repository, XSharedPreferences sync, RootShellHelper
├── xposed/                           # Module hook LSPosed (YouTubeShortsHook, FacebookReelsHook, TikTokHook)
├── app/                              # APK chính
│   ├── ui/                           # Compose theme + 4 màn hình (Focus, Schedule, Stats, Engine)
│   ├── service/                      # MonoFocusAccessibilityService, MonoFocusDnsVpnService
│   ├── receiver/                     # BootReceiver, ScheduleAlarmReceiver
│   ├── provider/                     # StatsReportProvider (nhận log chặn từ tiến trình LSPosed)
│   └── xposed/                       # XposedInit entry point & xposed_init metadata
└── magisk-module/                    # Nguồn & Gradle task đóng gói MonoFocus-Root-Module.zip
    ├── module.prop
    ├── customize.sh
    ├── service.sh
    ├── action.sh
    ├── post-fs-data.sh
    └── hosts/tiktok.hosts            # Danh sách domain TikTok chặn ở mức hệ thống
```

---

## 6. Lộ trình Triển khai (Phases)

- [ ] **Phase 1 — Khởi tạo cấu trúc Gradle & Core Policy Engine**
  - Thiết lập Gradle multi-module (`core:model`, `core:policy`, `core:data`, `xposed`, `app`, `magisk-module`).
  - Implement `ScheduleEvaluator`, `DomainMatcher`, `UrlMatcher`, và `DnsPacketCodec` kèm bộ Unit Test đầy đủ.
- [ ] **Phase 2 — Data Layer, Thống kê & Lịch trình**
  - Implement Room DB (`BlockEventDao`, `ScheduleRuleDao`), DataStore settings, `XSharedPreferences` bridge và `ScheduleAlarmScheduler`.
- [ ] **Phase 3 — Lớp Chặn Non-Root**
  - Implement `MonoFocusAccessibilityService` (chặn YT Shorts, FB Reels, TikTok app & Browser URL).
  - Implement `MonoFocusDnsVpnService` (local DNS-only TUN filter siêu nhẹ cho TikTok).
- [ ] **Phase 4 — Lớp Chặn Root (LSPosed + Root Shell + Magisk/KSU ZIP)**
  - Implement LSPosed hooks cho YouTube, Facebook, TikTok trong module `:xposed` và khai báo metadata LSPosed trong `app`.
  - Implement `RootShellHelper` (detect Root/LSPosed/Magisk, hỗ trợ `pm suspend` TikTok, đồng bộ `/data/adb/monofocus/`).
  - Tạo `magisk-module` và Gradle task đóng gói file `.zip` sẵn sàng flash trên Magisk / KernelSU / APatch.
- [ ] **Phase 5 — Giao diện Jetpack Compose (Material 3) & Verification**
  - Hoàn thiện 4 màn hình UI tối giản, kết nối ViewModel/StateFlow.
  - Chạy toàn bộ unit tests (`./gradlew test`), biên dịch APK (`./gradlew :app:assembleDebug`) và đóng gói Magisk/KSU ZIP (`./gradlew :magisk-module:packageMagiskModule`).

---

## 7. Các tùy chọn thiết kế cần chốt

1. **`pm suspend` TikTok ở chế độ Root:** Mặc định tắt (tùy chọn trong mục **Engine**, còn LSPosed hook + hosts chặn ngay) hay bật mặc định khi phát hiện Root?
2. **Package mở rộng:** Hỗ trợ sẵn YouTube ReVanced và Douyin (`com.ss.android.ugc.aweme`) ngay từ MVP?
3. **GitHub Actions CI:** Tự động build **APK** và **Magisk/KernelSU ZIP** khi push/release?
