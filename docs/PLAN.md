# Kiến trúc & Kế hoạch Triển khai — MonoFocus

## Cập nhật triển khai 0.3.0

Các giai đoạn bên dưới mô tả đề xuất ban đầu. Dấu chọn thể hiện phần mã đã triển khai. Việc xác nhận hành vi trên từng thiết bị được theo dõi riêng trong [kịch bản kiểm tra Android](DEVICE_CHECKS.md).

| Hạng mục | Cách hoạt động hiện tại |
| --- | --- |
| Phiên tạm thời | Công tắc tổng có ưu tiên cao nhất. Tiếp theo là phiên tập trung hoặc nghỉ còn hạn trên nền tảng được chọn, cuối cùng là chế độ 24/7, Lịch hoặc Tắt. Hạn phiên là một thời điểm tuyệt đối. Lịch hằng tuần theo giờ địa phương. |
| Lịch và Strict Mode | Tính mốc thay đổi sau khi hợp nhất các lịch, kể cả giờ trùng lặp khi đổi giờ mùa hè. Trước khi giảm bảo vệ, so sánh trạng thái hiện tại với kết quả dự kiến. Mở khóa khẩn cấp vẫn có hiệu lực trực tiếp. |
| LSPosed và Trợ năng | Trạng thái module tổng thể không xác định được phạm vi của từng ứng dụng. Khi nhận đúng báo cáo từ một gói, Trợ năng nhường gói đó trong 1,2 giây. Nếu IPC bị chặn, Trợ năng vẫn hoạt động và thống kê hook có thể thiếu. |
| Thống kê | Tổng hợp theo ngày trong Room, gộp các sự kiện cùng nền tảng dù đến sai thứ tự. CSV chỉ chứa thời điểm UTC, nền tảng và cơ chế. Thay đổi thiết lập Root không tự tạo lượt chặn vì chưa xác nhận người dùng đã mở ứng dụng. |
| Root | Tường lửa dùng iptables và ip6tables. Thao tác tự động chỉ gỡ đóng băng khi có dấu của MonoFocus khớp UID. Thiết bị chỉ có nftables cần được kiểm tra riêng. |
| Kiểm tra trước khi phân phối | Gradle chạy unit test, Lint và đóng gói. CI kiểm tra các script bằng tệp hosts mô phỏng rồi đối chiếu bản APK trong ZIP với đầu ra Release. |

> **Mục tiêu:** Xây dựng ứng dụng Android **MonoFocus** (Kotlin + Jetpack Compose Material 3) chặn triệt để **YouTube Shorts**, **TikTok (App + Web + DNS)** và **Facebook Reels**, phân phối dưới dạng **1 APK Hybrid** (chạy được cả **Non-root** lẫn **Root/LSPosed**) kèm **Magisk / KernelSU Module ZIP**.

---

## 1. Tổng quan Kiến trúc Hybrid Đa Tầng

MonoFocus tách biệt rõ **Policy Engine (Quyết định chặn)** và **Enforcement Engines (Cơ chế thực thi)** để cùng một bộ cấu hình & lịch trình có thể vận hành trơn tru ở cả chế độ Non-root và Root mà không trùng lặp logic.

```mermaid
flowchart TD
    UI["Jetpack Compose UI (Material 3 · Edge-to-Edge)\nFocus · Schedule · Stats · Engine · QS Tile"]
    Policy["Core Policy & Schedule Engine\n(BlockPolicyEvaluator · DomainMatcher · UrlMatcher · DnsPacketCodec)"]
    Storage["Config & Stats Layer\nDataStore · Room DB (KSP) · XposedConfigMirror · Root Bridge (libsu)"]

    UI --> Policy
    UI --> Storage
    Policy --> Storage

    subgraph NonRoot["Lớp 1: Non-Root (Mọi máy Android 8.0+)"]
        A11y["AccessibilityService\n· Đá khỏi YT Shorts & FB Reels\n· Chặn mở app TikTok\n· Chặn URL trên trình duyệt"]
        VPN["Local DNS-Filter VpnService\n· Fake DNS IPv4/IPv6 + protect() socket\n· Trả NXDOMAIN (IP+UDP checksum)\n· specialUse FGS (targetSdk 35)"]
    end

    subgraph Root["Lớp 2: Root / LSPosed / Magisk-KSU (Chặn sâu)"]
        LSP["LSPosed Module (:xposed trong APK)\n· Hook YT/FB: ẩn tab & chặn player (ID cache)\n· Hook TikTok: chặn ngay từ onCreate"]
        Shell["Root Shell Helper (libsu)\n· Tùy chọn pm suspend --user 0 TikTok\n· Tùy chọn UID Firewall (iptables/nftables)\n· Đồng bộ cấu hình & cấp quyền 1 chạm"]
        Magisk["Magisk / KernelSU Module (ZIP)\n· Bind-mount động hosts (marker)\n· Không xung đột AdAway, không cần reboot"]
    end

    Storage --> A11y
    Storage --> VPN
    Storage -->|"XSharedPreferences\n(JSON + MODE_WORLD_READABLE)"| LSP
    Storage --> Shell
    Shell --> Magisk
```

### Nguyên tắc điều phối Hybrid (Smart Engine Coordination & Deduplication)
- **Một nguồn cấu hình duy nhất qua `XposedConfigMirror`:** Đồng bộ 1 chiều từ DataStore và danh sách `ScheduleRule` (Room DB, serialize sang JSON gọn) vào một file `SharedPreferences` duy nhất với `MODE_WORLD_READABLE`. Do Android 7+ ném `SecurityException` khi không có LSPosed hook, thao tác mở `MODE_WORLD_READABLE` luôn bọc `runCatching` fallback về `MODE_PRIVATE` — đồng thời việc mở thành công được dùng làm tín hiệu phát hiện chính xác trạng thái **LSPosed Module Active**.
- **Chống đá đúp & chống đếm trùng giữa Non-root và Root:** Khi LSPosed đang active cho một target (ví dụ YouTube), `AccessibilityService` tự động bỏ qua app native của target đó (chỉ duy trì Browser URL blocker) để tránh vừa ẩn view vừa bắn `GLOBAL_ACTION_BACK` thừa và tránh ghi log thống kê 2 lần.

---

## 2. Cơ chế Chặn chi tiết theo từng Nền tảng

| Nền tảng | Non-Root (Accessibility + DNS VPN) | Root / LSPosed + Magisk/KSU |
| :--- | :--- | :--- |
| **TikTok**<br>`com.ss.android.ugc.trill` (VN/Asia)<br>`com.zhiliaoapp.musically` (Global)<br>`com.ss.android.ugc.trill.go`<br>`com.zhiliaoapp.musically.go`<br>`com.ss.android.ugc.aweme` (Douyin) | 1. **AccessibilityService**: phát hiện cửa sổ TikTok -> đá về Home ngay lập tức (kèm nhắc tập trung tối giản tùy chọn).<br>2. **Browser URL Blocker**: quét thanh địa chỉ trình duyệt (Chrome, Brave, Edge, Firefox, Samsung Internet, Cốc Cốc, Opera...) -> chặn `tiktok.com`, `vt.tiktok.com`, `vm.tiktok.com`.<br>3. **Local DNS VPN**: cấu hình DNS ảo cho cả IPv4 & IPv6 (`addDnsServer` + `addRoute(fakeDns, 32)`), dựng đủ **IP header + UDP header + checksum** để trả `NXDOMAIN` cho domain cốt lõi & CDN (`tiktok.com`, `tiktokv.com`, `tiktokcdn.com`, `byteoversea.com`, `ibytedtos.com`, `musical.ly`, `ttwstatic.com`...). Các truy vấn không khớp được forward ra upstream DNS qua socket đã gọi `vpnService.protect(socket)` để tránh loop vô hạn. | 1. **LSPosed Hook**: hook `Application`/`Activity.onCreate` -> `finishAffinity()` trước khi kịp render.<br>2. **UID Firewall (tùy chọn)**: chặn mạng trực tiếp theo UID app TikTok qua `iptables`/`nftables` (`-m owner --uid-owner`) — triệt để với HTTP-DNS fallback và subdomain động của app native.<br>3. **Root Suspend (mặc định TẮT, opt-in)**: chạy `pm suspend --user 0 <pkg>` để đóng băng app (tránh lỗi Work Profile); kèm cảnh báo rủi ro gỡ app khi đang đóng băng và nút **Unsuspend khẩn cấp** trong cả màn **Engine** lẫn `action.sh`.<br>4. **Magisk/KSU Hosts**: bind-mount động `/data/adb/monofocus/hosts.active` -> `/system/etc/hosts`, giúp rảnh slot VPN (dùng chung WireGuard/1.1.1.1). |
| **YouTube Shorts**<br>`com.google.android.youtube`<br>`app.revanced.android.youtube` (ReVanced) | 1. **AccessibilityService**: **tránh false positive** với kệ Shorts trên Home/Search (không chặn chỉ vì thấy `reel_recycler` hay text `"Shorts"`). Chỉ chặn khi phát hiện tín hiệu **full-screen player** (`reel_watch_player`, `reel_player_page_container`) hoặc tab `"Shorts"` có `isSelected == true` -> chuyển về tab Home hoặc `GLOBAL_ACTION_BACK` có debounce chống lặp.<br>2. **Browser URL Blocker**: chặn `youtube.com/shorts/*` và `m.youtube.com/shorts/*`. Với trình duyệt ẩn path `/shorts/` trên `url_bar` khi không focus (Chrome, Samsung Internet), fallback kiểm tra thêm title trang / node WebView khi đang ở `youtube.com`. | 1. **LSPosed Hook**: chặn deep-link & intent mở `/shorts/`.<br>2. Ẩn nút tab Shorts và view container mang resource đặc trưng (`reel_`, `shorts_`) một cách an toàn (bọc `runCatching`). **Hiệu năng:** resolve sẵn resource ID 1 lần khi app khởi động hoặc cache kết quả qua `SparseBooleanArray` (`id -> isBlocked`), không gọi `getResourceEntryName` lặp lại trong hot path cuộn/render. |
| **Facebook Reels**<br>`com.facebook.katana`<br>`com.facebook.lite` | 1. **AccessibilityService**: do Facebook hiện đại dùng **Litho/Bloks** (obfuscated view ID), không phụ thuộc cứng vào ID `reels_viewer`/`fb_shorts` mà nhận diện **đa tín hiệu**: tên `Activity` class, `contentDescription` đa ngôn ngữ VN/EN (như `"Reels"` / `"Thước phim"`), kết hợp cấu trúc full-screen vertical pager -> `GLOBAL_ACTION_BACK` có cooldown an toàn.<br>2. **Browser URL Blocker**: chặn `facebook.com/reel*`, `facebook.com/share/r/*`, `m.facebook.com/reel*` (có fallback title/WebView khi `url_bar` rút gọn). Link `fb.watch/*` để làm **tùy chọn tắt mặc định** vì dùng chung cho cả video thường và livestream. | 1. **LSPosed Hook**: chặn `Activity`/`Fragment` và `Intent` thuộc luồng `FbShorts` / `Reels` ngay khi khởi tạo.<br>2. Ẩn mục/tab Reels trên giao diện điều hướng Facebook (dùng cache/guard `runCatching` tương tự YouTube). |

### Lưu ý kỹ thuật bắt buộc cho từng lớp
- **Hiệu năng & quyền `AccessibilityService`:**
  - Khai báo whitelist `packageNames` trong XML cấu hình và áp dụng throttle/debounce **250–400 ms** cho `TYPE_WINDOW_CONTENT_CHANGED` để tiết kiệm pin và tránh giật lag.
  - **Android 13–15 Restricted Settings:** APK cài sideload bị hệ thống khóa nút bật Accessibility. Màn **Engine** phải hiển thị hướng dẫn mở khóa (*App Info -> dấu 3 chấm -> Allow restricted settings*); trên thiết bị Root cung cấp nút **cấp quyền một chạm qua `su`** (`appops` + `settings put secure enabled_accessibility_services`).
- **Ràng buộc `VpnService` trên Android 9–15 (`targetSdk = 35`):**
  - Bắt buộc khai báo `android:foregroundServiceType="specialUse"` (kèm `<property>` mô tả) để tránh crash `MissingForegroundServiceTypeException` khi gọi `startForeground()`.
  - **Private DNS (DoT) & Chrome Secure DNS (DoH):** đi qua port 853/443 nên bypass hoàn toàn DNS VPN UDP/53. Đọc `Settings.Global.PRIVATE_DNS_MODE` để **phát hiện và cảnh báo trên màn Engine** khi người dùng đang bật Private DNS (kèm hướng dẫn tắt hoặc chuyển sang DoH off/Root mode).
- **Magisk / KernelSU Dynamic Hosts:**
  - ZIP phải có đầy đủ `META-INF/com/google/android/update-binary` và `META-INF/com/google/android/updater-script` (`#MAGISK`).
  - Không ghi đè trực tiếp `/system/etc/hosts`; dùng **bind-mount động** trong `service.sh` từ `/data/adb/monofocus/hosts.active` -> `/system/etc/hosts` và chỉ chèn/xóa khối nằm giữa marker `# >>> MONOFOCUS` ... `# <<< MONOFOCUS`. Cách này tương thích **AdAway** và bật/tắt theo lịch tức thì không cần reboot (kèm flush DNS cache).
  - Ghi rõ cả `0.0.0.0` (IPv4) lẫn `::` (IPv6). Lưu ý giới hạn kỹ thuật: `/etc/hosts` **không hỗ trợ wildcard** (`*.tiktokv.com`) và không chặn được HTTP-DNS trong app native — vì vậy cần kết hợp LSPosed Hook / tùy chọn UID Firewall khi Root.

> [!NOTE]
> **Đồng bộ cấu hình & Thống kê giữa App chính và tiến trình LSPosed:**
> - **Cấu hình (`XposedConfigMirror`):** Ghi cả trạng thái bật/tắt từng target lẫn `ScheduleRule` dạng JSON vào `SharedPreferences` (`MODE_WORLD_READABLE`, fallback `MODE_PRIVATE`). Trong hook, dùng `XSharedPreferences.reload()` khi `hasFileChanged()` (throttle **3–5 giây**) để cập nhật real-time không cần reboot mà không gây overhead đọc đĩa.
> - **Thống kê (`StatsReportProvider`):** Kiểm tra `Binder.getCallingUid()` để chống app lạ spam dữ liệu, đồng thời **batch/debounce trên background thread** trong hook nhằm tránh đánh thức cold-start tiến trình MonoFocus liên tục gây hao pin.
> - **Rủi ro Package Visibility (Android 11+ `AppsFilter`):** App đích (YouTube/FB/TikTok) không khai báo `<queries>` cho MonoFocus nên gọi `ContentProvider`/Broadcast trực tiếp có thể bị hệ thống chặn (trả về `null`). Cần **kiểm chứng sớm IPC thực tế ở Phase 4** và giữ sẵn phương án fallback (ví dụ `libxposed` / remote service / ghi log trung gian khi Root).
> - **Magisk/KSU:** Đồng bộ `/data/adb/monofocus/config.env` và cập nhật khối marker trong `hosts.active` qua `libsu` khi thay đổi cấu hình/lịch trình.

---

## 3. Tính năng Lịch trình, Thống kê & Chống tự lách

### 3.1. Lịch trình (Schedule Engine)
- **Chế độ hoạt động linh hoạt:**
  - *Luôn chặn (24/7)* — mặc định cho từng nền tảng.
  - *Theo lịch trình* — hỗ trợ nhiều khung giờ (ví dụ: *Giờ làm việc 08:00–17:30 T2–T6*, *Chặn đêm 22:00–07:00*).
  - Mỗi quy tắc cho phép chọn: tên quy tắc, giờ bắt đầu/kết thúc, các thứ trong tuần, và các nền tảng áp dụng (YT Shorts / FB Reels / TikTok).
- **Quy tắc xử lý edge cases (`ScheduleEvaluator`):**
  - **Vắt qua nửa đêm** (ví dụ *Thứ 2, 22:00–07:00*): kiểm tra `(today in days && now >= start) || (yesterday in days && now < end)` (nhờ đó `02:00` sáng Thứ 3 vẫn được chặn).
  - **Nhiều quy tắc chồng lấp:** kết hợp bằng phép **OR** (chỉ cần 1 rule đang khớp là chặn).
  - **Chưa có rule nào bật** khi đang chọn chế độ *"Theo lịch trình"*: **không chặn** và hiển thị cảnh báo rõ trên màn Focus/Schedule.
- **Đảm bảo chính xác trên Android 14/15 (`targetSdk = 35`):**
  - Kiểm tra `alarmManager.canScheduleExactAlarms()` trước khi gọi `setExactAndAllowWhileIdle()`; nếu chưa được cấp quyền thì fallback về `setAndAllowWhileIdle()` và hiện nút xin quyền trên UI (tránh crash `SecurityException`).
  - Đăng ký `BroadcastReceiver` cho đủ sự kiện: `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED` và `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.
  - Cả `AccessibilityService` lẫn `LSPosed Hook` đều tự đối chiếu `ScheduleEvaluator.isBlockedNow(target, now)` từ cấu hình cục bộ (`DataStore` / `XSharedPreferences`) tại thời điểm chặn nên không bao giờ bị trễ kể cả trong Doze mode.

### 3.2. Thống kê (Stats & Insights)
- **Lưu trữ (Room DB qua KSP):** bảng `block_events` (`id`, `timestamp`, `target`, `mechanism`, `packageName`).
- **Chống đếm trùng (Cooldown):** Áp dụng **cooldown 10–30 giây theo từng target** trước khi ghi `BlockEvent` vào Room để một lần bấm vào Shorts/Reels không bị đếm thành 3–4 sự kiện làm sai lệch chỉ số *thời gian tiết kiệm*.
- **Hiển thị trên UI:**
  - Tổng số lần chặn **Hôm nay / 7 ngày / Toàn thời gian**.
  - Phân tách theo nền tảng (**YouTube Shorts**, **TikTok**, **Facebook Reels**) và cơ chế (**Accessibility**, **DNS VPN**, **LSPosed**, **Root**).
  - Biểu đồ cột 7 ngày tối giản vẽ trực tiếp bằng **Jetpack Compose Canvas** (nhẹ, không thêm thư viện biểu đồ nặng).
  - Ước tính thời gian tập trung đã tiết kiệm được.

### 3.3. Chống tự lách (Strict / Friction Mode — tùy chọn, mặc định TẮT)
- Tùy chọn tạo độ ma sát trước khi tắt bảo vệ trong khung giờ đang hoạt động: yêu cầu **đếm ngược 15–30 giây** hoặc **nhập câu xác nhận ngắn** trước khi cho phép gạt tắt.

---

## 4. Thiết kế Giao diện & Trải nghiệm (MonoFocus Design Direction)

- **Phong cách:** Tối giản, độ tương phản cao theo tinh thần *MonoFocus* — bảng màu đơn sắc (OLED Black / Off-White) kết hợp 1 màu nhấn trạng thái (Emerald/Slate khi bảo vệ hoạt động, Amber cho cảnh báo quyền/cấu hình).
- **Android 15 Edge-to-Edge:** `targetSdk = 35` bắt buộc giao diện tràn viền -> gọi `enableEdgeToEdge()` và áp dụng chuẩn `WindowInsets` trong Compose `Scaffold`.
- **Phản hồi chặn tối giản:** Hiển thị Toast/Snackbar gọn 1.5s khi chặn (có thể tắt) để người dùng nhận biết MonoFocus vừa chặn chứ không tưởng YouTube/Facebook bị lỗi crash.
- **Quick Settings Tile:** Cho phép xem nhanh trạng thái và bật/tắt bảo vệ trực tiếp từ thanh thông báo (tôn trọng Friction Mode nếu đang bật).
- **Cấu trúc 4 màn hình (Navigation Bar gọn gàng):**
  1. **Focus (Home):** Nút gạt tổng thể, trạng thái bảo vệ hiện tại (Non-root / Root + LSPosed / Magisk), thẻ bật/tắt nhanh cho YT Shorts, TikTok, FB Reels, tóm tắt số lần chặn hôm nay.
  2. **Schedule:** Danh sách khung giờ chặn, tạo/sửa/xóa lịch trình, chọn thứ & nền tảng, cảnh báo khi không có rule active hoặc thiếu quyền Exact Alarm.
  3. **Stats:** Số liệu tổng quan, biểu đồ 7 ngày, phân bổ theo nền tảng/cơ chế và nhật ký các lần chặn gần nhất.
  4. **Engine (Setup & Root):**
     - Kích hoạt Accessibility & DNS VPN một chạm, kèm hướng dẫn mở khóa **Android 13+ Restricted Settings** và nút cấp quyền Accessibility qua `su` (nếu Root).
     - Cảnh báo khi phát hiện **Private DNS (DoT)** đang bật hoặc thiếu quyền Exact Alarm.
     - Tự động kiểm tra trạng thái Root (`libsu`), LSPosed module active (qua probe `MODE_WORLD_READABLE`), và Magisk/KernelSU module.
     - Tùy chọn nâng cao: `pm suspend --user 0` TikTok (kèm nút **Unsuspend khẩn cấp**), UID Firewall (`iptables`/`nftables`), Strict/Friction Mode, chặn `fb.watch/*`.
     - **Diagnostic / Node Inspector Dump:** xuất log & cấu trúc Accessibility cửa sổ gần nhất (đã che nội dung nhạy cảm) để cập nhật selector khi YouTube/Facebook đổi giao diện.

---

## 5. Cấu trúc Dự án & Tech Stack

- **Ngôn ngữ & Build:** Kotlin 2.0+, **Compose Compiler Gradle Plugin** (`org.jetbrains.kotlin.plugin.compose`), Gradle Kotlin DSL (Version Catalog `libs.versions.toml`), AGP 8.7+, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, Java 17/21 bytecode target.
- **DI & Annotation Processing:** **Manual DI (`AppContainer`)** thay cho Hilt để giữ APK siêu nhẹ & build nhanh; dùng **KSP** cho Room (không dùng `kapt`).
- **Thư viện cốt lõi:** Jetpack Compose + Material 3, Navigation Compose, Room (KSP), Preferences DataStore, Coroutines/Flow, `com.github.topjohnwu.libsu:core` (tránh deadlock `Runtime.exec("su")`, tương thích tốt Magisk/KernelSU/APatch), `de.robv.android.xposed:api:82` (`compileOnly`).
- **Module `:xposed`:** Cấu hình `com.android.library` (vì cần truy cập Android SDK classes `View`/`Activity`/`Intent`) + khai báo `proguard-rules.pro` ở `:app` để `-keep` `XposedInit` và toàn bộ hook classes khỏi bị R8 xóa ở bản Release.

```text
MonoFocus/
├── .github/
│   └── workflows/ci.yml              # Build APK + Magisk/KSU ZIP & chạy unit test
├── gradle/
│   └── libs.versions.toml            # Quản lý tập trung phiên bản dependency
├── settings.gradle.kts
├── build.gradle.kts
├── core/
│   ├── model/                        # BlockTarget, BlockMechanism, ScheduleRule, BlockEvent, EngineStatus
│   ├── policy/                       # Pure Kotlin: ScheduleEvaluator, DomainMatcher, UrlMatcher, DnsPacketCodec
│   └── data/                         # Room DB (KSP), DataStore Repository, XposedConfigMirror, RootShellHelper (libsu)
├── xposed/                           # Android Library: YouTubeShortsHook, FacebookReelsHook, TikTokHook (ID cache)
├── app/                              # APK chính
│   ├── proguard-rules.pro            # -keep XposedInit & các hook classes cho bản Release
│   ├── ui/                           # Compose theme (Edge-to-Edge) + 4 màn hình (Focus, Schedule, Stats, Engine)
│   ├── service/                      # MonoFocusAccessibilityService, MonoFocusDnsVpnService, MonoFocusTileService
│   ├── receiver/                     # BootReceiver, ScheduleAlarmReceiver (time/tz/update/exact-alarm)
│   ├── provider/                     # StatsReportProvider (UID check + batch report từ tiến trình LSPosed)
│   └── xposed/                       # XposedInit entry point & xposed_init/xposed_scope metadata
└── magisk-module/                    # Nguồn & Gradle task đóng gói MonoFocus-Root-Module.zip
    ├── META-INF/com/google/android/
    │   ├── update-binary             # Script cài đặt chuẩn Magisk / KernelSU / APatch
    │   └── updater-script            # #MAGISK
    ├── module.prop
    ├── customize.sh
    ├── service.sh                    # Bind-mount động hosts.active -> /system/etc/hosts
    ├── action.sh                     # Bật/tắt nhanh & Unsuspend khẩn cấp TikTok
    ├── post-fs-data.sh
    └── hosts/tiktok.hosts            # Danh sách domain TikTok (0.0.0.0 + ::)
```

---

## 6. Lộ trình Triển khai (Phases)

- [x] **Phase 1 — Khởi tạo cấu trúc Gradle & Core Policy Engine**
  - Thiết lập Gradle multi-module (`core:model`, `core:policy`, `core:data`, `xposed` dạng `com.android.library`, `app`, `magisk-module`), Compose Compiler plugin, KSP và Manual DI (`AppContainer`).
  - Implement `ScheduleEvaluator` (hỗ trợ vắt qua nửa đêm, OR nhiều rule, empty rule = allow), `DomainMatcher`, `UrlMatcher` (tách riêng `fb.watch/*` tùy chọn), `DnsPacketCodec` (IPv4/IPv6 + IP/UDP header & checksum) kèm bộ Unit Test đầy đủ.
- [x] **Phase 2 — Data Layer, Thống kê & Lịch trình**
  - Implement Room DB (`BlockEventDao` có cooldown chống đếm trùng, `ScheduleRuleDao`), DataStore settings, `XposedConfigMirror` (`MODE_WORLD_READABLE` + `runCatching` fallback + JSON `ScheduleRule`).
  - Implement `ScheduleAlarmScheduler` (check `canScheduleExactAlarms()` + fallback `setAndAllowWhileIdle()`) và các Receiver (`BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `TIME_CHANGED`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`).
- [x] **Phase 3 — Lớp Chặn Non-Root**
  - Implement `MonoFocusAccessibilityService` (whitelist package, throttle 250–400 ms, heuristic full-screen YT Shorts, đa tín hiệu Litho/Bloks cho FB Reels, fallback title/WebView trình duyệt, Smart Coordination nhường LSPosed khi active, Node Inspector Dump đã che nội dung nhạy cảm).
  - Implement `MonoFocusDnsVpnService` (fake DNS IPv4/IPv6, `protect()` upstream socket, `foregroundServiceType="specialUse"`, phát hiện Private DNS).
- [x] **Phase 4 — Lớp Chặn Root (LSPosed + `libsu` + Magisk/KSU ZIP)**
  - Implement LSPosed hooks cho YouTube/ReVanced, Facebook, TikTok/Douyin (kèm resource ID cache `SparseBooleanArray`, `XSharedPreferences.reload()` throttle 3–5s, khai báo `proguard-rules.pro`).
  - Kiểm chứng IPC `StatsReportProvider` trên Android 11+ (UID check, batch/debounce background, đánh giá tác động `AppsFilter` & fallback nếu cần).
  - Implement `RootShellHelper` dùng `libsu` (detect Root/LSPosed/Magisk, `pm suspend --user 0` opt-in + Unsuspend khẩn cấp, UID Firewall `iptables`/`nftables`, cấp quyền Accessibility 1 chạm, đồng bộ `/data/adb/monofocus/`).
  - Hoàn thiện `magisk-module` (đủ `META-INF/`, bind-mount động marker, `action.sh` có Unsuspend) và Gradle task đóng gói `.zip`.
- [x] **Phase 5 — Giao diện Jetpack Compose (Material 3), UX & CI**
  - Hoàn thiện 4 màn hình Edge-to-Edge, `MonoFocusTileService` (Quick Settings Tile), phản hồi Toast/Snackbar tối giản, Strict/Friction Mode và Diagnostic Dump.
  - Thiết lập `.github/workflows/ci.yml` tự động chạy unit test, build Debug/Release APK và đóng gói Magisk/KernelSU ZIP.
  - Kiểm chứng cuối: `./gradlew test`, `./gradlew :app:assembleDebug` và `./gradlew :magisk-module:packageMagiskModule`.

---

## 7. Các quyết định thiết kế đã chốt

1. **`pm suspend` TikTok ở chế độ Root:** **Mặc định TẮT** (tùy chọn opt-in trong màn **Engine**, kèm cảnh báo tránh kẹt đóng băng khi gỡ app và nút **Unsuspend khẩn cấp** trong cả UI lẫn `action.sh`). LSPosed hook + hosts động / UID firewall đã chặn hiệu quả mà không làm mất thông báo hay rủi ro kẹt app.
2. **Package mở rộng ngay từ MVP:** **Hỗ trợ sẵn** YouTube ReVanced (`app.revanced.android.youtube`), Douyin (`com.ss.android.ugc.aweme`) và TikTok Lite (`com.ss.android.ugc.trill.go`, `com.zhiliaoapp.musically.go`) trong `TargetPackages` và `xposed_scope`.
3. **GitHub Actions CI:** **Có** — tích hợp `.github/workflows/ci.yml` ở cuối Phase 5 để tự động chạy test, build **APK** và đóng gói **Magisk/KernelSU ZIP** khi push/release.
