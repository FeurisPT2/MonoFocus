# MonoFocus

Ứng dụng Android **MonoFocus** (Kotlin 2.1 + Jetpack Compose Material 3) chặn triệt để **YouTube Shorts**, **TikTok / Douyin (App + Web + DNS)** và **Facebook Reels**. Phân phối dưới dạng **1 APK Hybrid** (chạy được trên **Android 8.0–15 / `targetSdk = 35`**, cả **Non-Root** lẫn **Root/LSPosed**) kèm **Magisk / KernelSU / APatch Module ZIP**.

---

## Tính năng cốt lõi

| Lớp / Nhóm | Chi tiết triển khai |
| :--- | :--- |
| **Non-Root (`AccessibilityService`)** | · Đá khỏi **TikTok / Lite / Douyin** (`GO_HOME`), **YouTube Shorts / ReVanced** (chống false positive kệ Shorts trên Home/Search, ưu tiên bấm tab Home trước khi `BACK`), và **Facebook Reels / Lite** (đa tín hiệu cho Litho/Bloks VN/EN).<br>· Chặn URL trên trình duyệt phổ biến (`youtube.com/shorts/*`, `facebook.com/reel*`, `facebook.com/share/r/*`, `tiktok.com`, `vt.tiktok.com`, `vm.tiktok.com`, tùy chọn `fb.watch/*`) kèm fallback nội dung WebView khi `url_bar` rút gọn. |
| **Non-Root (`Local DNS-Filter VpnService`)** | · Định tuyến DNS ảo IPv4 & IPv6 (`10.111.222.2` / `fd00:1111:2222::2`), chỉ bắt DNS UDP/53 và trả `NXDOMAIN` cho domain TikTok/Douyin (không proxy traffic thường).<br>· Forward upstream qua socket đã gọi `protect(socket)`, khai báo Foreground Service `specialUse` chuẩn Android 14/15.<br>· Tự phát hiện và cảnh báo khi thiết bị đang bật **Private DNS (DoT)**. |
| **Root / LSPosed (`:xposed` + `libsu`)** | · Hook **TikTok/Douyin** (`finishAffinity()` ngay trong `onCreate`), **YouTube/ReVanced** & **Facebook/Lite** (chặn deep-link/Activity & ẩn view bằng cache `SparseBooleanArray`).<br>· Đồng bộ cấu hình & lịch trình thời gian thực qua `XSharedPreferences` (`XposedConfigMirror`) không cần reboot.<br>· Smart Engine Coordination: tự nhường app native cho LSPosed khi active để tránh đá đúp & đếm trùng.<br>· Tùy chọn **UID Firewall** (`iptables`/`ip6tables`), **cấp quyền Accessibility 1 chạm qua `su`**, và **`pm suspend --user 0`** (mặc định TẮT, opt-in kèm nút Unsuspend khẩn cấp). |
| **Magisk / KernelSU / APatch Module** | · Bind-mount động `/data/adb/monofocus/hosts.active` → `/system/etc/hosts` theo vùng marker (tương thích AdAway, bật/tắt tức thì không cần reboot, hỗ trợ cả `0.0.0.0` và `::`).<br>· Script `action.sh` tích hợp **Unsuspend khẩn cấp** toàn bộ gói TikTok/Douyin và bật/tắt nhanh hosts. |
| **Lịch trình, Thống kê & UX** | · Lịch trình 24/7 hoặc theo khung giờ (hỗ trợ vắt qua nửa đêm, OR nhiều quy tắc, Exact Alarm fallback `setAndAllowWhileIdle()`).<br>· Thống kê Hôm nay / 7 ngày / Toàn thời gian, biểu đồ cột 7 ngày vẽ trực tiếp bằng Compose `Canvas`, cooldown chống đếm trùng theo từng target.<br>· Giao diện OLED Monochrome Edge-to-Edge, **Quick Settings Tile**, **Strict / Friction Mode** (đếm ngược + nhập `"TOI MUON TAT"`), và **Diagnostic / Node Inspector Dump** (tự động che email, dãy số dài, query URL và text tự do). |

---

## Cài đặt nhanh

Tải bản build mới nhất tại **[GitHub Releases](https://github.com/FeurisPT2/MonoFocus/releases)**.

### Chế độ Non-Root (Mọi máy Android 8.0+)
1. Cài đặt `MonoFocus-v0.1.0-debug.apk` (hoặc tự ký `MonoFocus-v0.1.0-release-unsigned.apk`).
2. Mở tab **Engine → Mở Accessibility** và bật **MonoFocus**.
   - **Android 13–15 (Restricted Settings):** Nếu công tắc bị khóa, nhấn **App Info → dấu 3 chấm góc phải → Cho phép cài đặt bị hạn chế (Allow restricted settings)** rồi quay lại bật Accessibility.
3. (Tùy chọn) Bật **Local DNS VPN** để chặn DNS TikTok trên toàn máy. Nếu có cảnh báo **Private DNS (DoT)**, hãy tắt Private DNS để tránh bypass cổng 853.

### Chế độ Root / LSPosed / Magisk-KSU
1. Cài APK MonoFocus, mở **LSPosed Manager**, kích hoạt module **MonoFocus** và tích chọn các app mục tiêu (scope đã khai báo sẵn 9 package).
2. Khởi động lại app mục tiêu (không cần reboot máy khi đổi lịch trình về sau).
3. (Tùy chọn) Flash `MonoFocus-Root-Module-v0.1.0.zip` trong **Magisk / KernelSU / APatch** để chặn hosts hệ thống mà vẫn rảnh slot VPN.
4. Trong tab **Engine**, bạn có thể bật thêm **UID Firewall (`iptables`/`ip6tables`)**, **cấp quyền Accessibility 1 chạm**, hoặc **pm suspend** TikTok (có nút **Unsuspend khẩn cấp** trong cả app lẫn `action.sh`).

---

## Cấu trúc dự án

```text
MonoFocus/
├── .github/workflows/ci.yml   # Tự động test, build Debug/Release APK & Magisk ZIP
├── core/
│   ├── model/                 # Models, TargetPackages, FocusConfigCodec, IPC contracts
│   ├── policy/                # Pure Kotlin: ScheduleEvaluator, DomainMatcher, UrlMatcher, DnsPacketCodec
│   └── data/                  # Room DB (KSP), DataStore, XposedConfigMirror, RootShellHelper (libsu)
├── xposed/                    # LSPosed hooks (TikTok, YouTube/ReVanced, Facebook/Lite)
├── app/                       # Compose Material 3 UI, AccessibilityService, DnsVpnService, TileService, Provider
└── magisk-module/             # Magisk / KernelSU / APatch module source & ZIP packager
```

## Build & Kiểm chứng

Yêu cầu: **JDK 17** và **Android SDK Platform 35**.

```bash
# Chạy toàn bộ unit tests (50 tests)
./gradlew :core:model:test :core:policy:test :core:data:testDebugUnitTest :xposed:testDebugUnitTest :app:testDebugUnitTest

# Build Debug APK, Release APK (R8) và Magisk/KernelSU ZIP
./gradlew :app:assembleDebug :app:assembleRelease :magisk-module:packageMagiskModule
```

Đầu ra:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release-unsigned.apk`
- `magisk-module/build/outputs/MonoFocus-Root-Module.zip`

## Tài liệu & Giấy phép

- [Kiến trúc & Kế hoạch Triển khai](docs/PLAN.md)
- Giấy phép: xem [LICENSE](LICENSE)
