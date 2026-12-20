# ![MonoFocus](docs/brand/banner.png)

**Tập trung vào một việc.**

Ứng dụng Android **MonoFocus** (Kotlin 2.1 + Jetpack Compose Material 3) hỗ trợ chặn **YouTube Shorts**, **TikTok / Douyin (App + Web + DNS)** và **Facebook Reels**. Phân phối dưới dạng **1 APK Hybrid** (chạy được trên **Android 8.0–15 / `targetSdk = 35`**, cả **Non-Root** lẫn **Root/LSPosed**) kèm **Magisk / KernelSU / APatch Module ZIP**.

---

## Điểm mới trong bản 0.3.0

Màn hình Bảo vệ hiển thị số lượt chặn hôm nay và xu hướng trong 7 ngày. Chạm biểu đồ để mở Thống kê, chọn cột của một ngày để xem chi tiết theo nền tảng, cơ chế chặn và nhật ký. Nhật ký chỉ lọc trong 30 sự kiện gần nhất. Xuất CSV vẫn bao gồm toàn bộ lịch sử.

Mục Lịch có ba mẫu giờ sẵn dùng. Mục Cài đặt tập hợp các lớp bảo vệ, cách đếm lượt chặn và chế độ nghiêm ngặt. Giao diện dùng chung bảng màu xanh bạc hà cho cả hai chế độ sáng và tối.


Biểu tượng chữ M và chấm xanh xuất hiện trên màn hình chính Android, khi mở ứng dụng và ở đầu màn Bảo vệ. Chạm nút thông tin ở góc trên bên phải để xem phiên bản và cách MonoFocus xử lý dữ liệu. Thanh điều hướng có bộ biểu tượng riêng cho Bảo vệ, Lịch, Thống kê và Cài đặt.

Xem [logo, biểu tượng và bảng màu](docs/brand/README.md).

## Điểm mới trong bản 0.2.0

- **Hẹn giờ nhanh** ở màn Bảo vệ cho phép chọn từng nền tảng và thời lượng. Phiên tập trung kéo dài 15–120 phút, phiên nghỉ kéo dài 5–60 phút. Một phiên tại một thời điểm. Khi hết giờ hoặc kết thúc sớm, ứng dụng áp dụng lại chế độ hiện tại. Tắt công tắc tổng sẽ hủy phiên.
- **Lịch** cho phép chuyển các nền tảng đã chọn sang chế độ Lịch ngay khi lưu. Nếu giữ nguyên 24/7 hoặc Tắt, quy tắc không thay đổi chế độ đó. Mốc tiếp theo trên thẻ nền tảng bỏ qua những ranh giới không làm thay đổi trạng thái chặn.
- **Strict Mode** có thời gian chờ 15, 20, 25 hoặc 30 giây. Xác nhận cũng áp dụng khi sửa hoặc xóa lịch, đổi chế độ, bắt đầu nghỉ hoặc dừng bộ lọc DNS làm giảm bảo vệ đang áp dụng. Nút mở khóa TikTok khẩn cấp luôn dùng được.
- **Thống kê** cho phép chạm vào một cột để xem phân bổ của ngày đó và lọc theo nền tảng trong 30 lượt gần nhất. Xuất CSV dùng trình chọn tệp của Android, bao gồm toàn bộ lịch sử với thời gian UTC, nền tảng và cơ chế. Không xuất tên gói, URL hay nội dung màn hình. Thời gian tiết kiệm là ước tính 5 phút/lượt.
- **Cài đặt** cho phép chọn khoảng gộp lượt chặn 10–30 giây, thêm ô Cài đặt nhanh, xem lỗi đồng bộ Root và thử lại. Tên lịch do người dùng nhập không được ghi vào bản cấu hình chia sẻ cho LSPosed.

## Tính năng cốt lõi

| Lớp / Nhóm | Chi tiết triển khai |
| :--- | :--- |
| **Non-Root (`AccessibilityService`)** | · Đá khỏi **TikTok / Lite / Douyin** (`GO_HOME`), **YouTube Shorts / ReVanced** (chống false positive kệ Shorts trên Home/Search, ưu tiên bấm tab Home trước khi `BACK`), và **Facebook Reels / Lite** (đa tín hiệu cho Litho/Bloks VN/EN).<br>· Chặn URL trên trình duyệt phổ biến (`youtube.com/shorts/*`, `facebook.com/reel*`, `facebook.com/share/r/*`, `tiktok.com`, `vt.tiktok.com`, `vm.tiktok.com`, tùy chọn `fb.watch/*`) kèm fallback nội dung WebView khi `url_bar` rút gọn. |
| **Non-Root (`Local DNS-Filter VpnService`)** | · Định tuyến DNS ảo IPv4 & IPv6 (`10.111.222.2` / `fd00:1111:2222::2`), chỉ bắt DNS UDP/53 và trả `NXDOMAIN` cho domain TikTok/Douyin (không proxy traffic thường).<br>· Chỉ chuyển tiếp đến máy chủ DNS của mạng đang dùng qua socket `protect(socket)`, khai báo Foreground Service `specialUse` chuẩn Android 14/15.<br>· Tự phát hiện và cảnh báo khi thiết bị đang bật **Private DNS (DoT)**. |
| **Root / LSPosed (`:xposed` + `libsu`)** | · Hook **TikTok/Douyin** (`finishAffinity()` ngay trong `onCreate`), **YouTube/ReVanced** & **Facebook/Lite** (chặn deep-link/Activity & ẩn view bằng cache `SparseBooleanArray`).<br>· Đồng bộ cấu hình & lịch trình thời gian thực qua `XSharedPreferences` (`XposedConfigMirror`) không cần reboot.<br>· Trợ năng tạm nhường đúng gói ứng dụng vừa gửi báo cáo từ hook hợp lệ. Nếu IPC không khả dụng, Trợ năng vẫn xử lý độc lập.<br>· Tùy chọn **UID Firewall** (`iptables`/`ip6tables`), **cấp quyền Accessibility 1 chạm qua `su`**, và **`pm suspend --user 0`** (mặc định TẮT, opt-in kèm nút Unsuspend khẩn cấp). |
| **Magisk / KernelSU / APatch Module** | · Hỗ trợ **Hot Install (không cần reboot)**: bật `MODULE_HOT_INSTALL_REQUEST` + `hotinstall.sh` cho KernelSU, đồng thời kích hoạt live hosts & APK ngay trong `customize.sh` (trong global mount namespace PID 1 qua `nsenter`) kèm script dự phòng `/data/adb/monofocus/apply_hosts.sh` cho Magisk/APatch.<br>· Bind-mount động `/data/adb/monofocus/hosts.active` → `/system/etc/hosts` theo vùng marker (tương thích AdAway, bật/tắt tức thì, hỗ trợ cả `0.0.0.0` và `::`).<br>· Script `action.sh` tích hợp **Unsuspend khẩn cấp** toàn bộ gói TikTok/Douyin và bật/tắt nhanh hosts. |
| **Chọn chế độ Root / Non-Root** | · Tự động phát hiện trình quản lý Root (**KernelSU**, **Magisk**, **APatch**, hoặc `su` thường) và hiển thị hộp thoại chọn chế độ ở lần đầu phát hiện.<br>· Bộ chuyển nhanh **`Non-Root \| Root`** trong tab **Cài đặt**, tự động đảo thứ tự section ưu tiên, tạm nghỉ/khôi phục các lớp LSPosed, Hosts, UID Firewall & Suspend đồng bộ. |
| **Lịch trình, Thống kê & UX** | · Lịch trình 24/7 hoặc theo khung giờ (hỗ trợ vắt qua nửa đêm, OR nhiều quy tắc, Exact Alarm fallback `setAndAllowWhileIdle()`).<br>· Thống kê Hôm nay / 7 ngày / Toàn thời gian, biểu đồ cột 7 ngày tương tác, cooldown chống đếm trùng theo từng target.<br>· Giao diện MonoFocus Edge-to-Edge, **Quick Settings Tile**, **Strict / Friction Mode** (đếm ngược + nhập `"TOI MUON TAT"`), và **Diagnostic / Node Inspector Dump** (tự động che email, dãy số dài, query URL và text tự do). |

---

## Cài đặt nhanh

Bản build cục bộ nằm trong các thư mục đầu ra ở cuối trang. Các bản đã phát hành có trên [GitHub Releases](https://github.com/FeurisPT2/MonoFocus/releases).

### Chế độ Non-Root (Mọi máy Android 8.0+)
1. Cài đặt **`app-release.apk`** đã ký số.
2. Mở tab **Cài đặt → Mở Trợ năng** và bật **MonoFocus**.
   - **Android 13–15 (Restricted Settings):** Nếu công tắc bị khóa, nhấn **App Info → dấu 3 chấm góc phải → Cho phép cài đặt bị hạn chế (Allow restricted settings)** rồi quay lại bật Accessibility.
3. (Tùy chọn) Bật **Local DNS VPN** để chặn DNS TikTok trên toàn máy. Nếu có cảnh báo **Private DNS (DoT)**, hãy tắt Private DNS để tránh bypass cổng 853.

### Chế độ Root / LSPosed / Magisk-KSU
1. Flash **`MonoFocus-Root-Module.zip`** trong **Magisk / KernelSU / APatch** — module đã **tích hợp sẵn `MonoFocus.apk` đã ký số**, hỗ trợ **Hot Install (không cần reboot)** và sẽ **tự động cài đặt app + kích hoạt dynamic hosts ngay khi flash** (hoặc ở lần khởi động kế tiếp nếu flash từ Recovery).
   - *Lưu ý:* Trên Magisk gốc, Manager có thể vẫn hiện nhắc reboot cho tới lần khởi động lại tiếp theo nhưng APK và Hosts đã hoạt động live ngay lập tức. Nếu máy đang cài bản `debug.apk` cũ (khác chữ ký), hãy gỡ bản cũ trước rồi flash/khởi động lại.
2. Khi mở app lần đầu có quyền Root, chọn **Dùng chế độ Root** (hoặc **Không dùng Root** nếu bạn không muốn app can thiệp LSPosed/Hosts/Firewall). Có thể đổi lại bất cứ lúc nào trong tab **Cài đặt**.
3. Mở **LSPosed Manager**, kích hoạt module **MonoFocus** và tích chọn các app mục tiêu (scope đã khai báo sẵn 9 package), sau đó khởi động lại app mục tiêu.
4. Trong tab **Cài đặt**, bạn có thể bật thêm **UID Firewall (`iptables`/`ip6tables`)**, **cấp quyền Accessibility 1 chạm**, hoặc **pm suspend** TikTok (có nút **Unsuspend khẩn cấp** trong cả app lẫn `action.sh`).

---

## Giới hạn và cách kiểm tra

- Android chỉ cho một VPN người dùng hoạt động tại một thời điểm. Local DNS VPN chỉ lọc UDP/53 gửi tới DNS ảo. Private DNS, DNS bảo mật của trình duyệt và kết nối theo IP có thể đi ngoài bộ lọc. Khi không có DNS hợp lệ từ mạng, VPN trả lỗi phân giải thay vì gửi truy vấn đến một máy chủ công cộng khác.
- Các quyền Trợ năng, VPN, báo thức chính xác, phạm vi LSPosed và khả năng đọc giao diện phụ thuộc thiết bị. Nếu thiếu quyền báo thức chính xác, chuyển đổi Hosts, đóng băng và tường lửa có thể trễ. Ô Cài đặt nhanh phản ánh công tắc tổng. Khi Strict Mode đang bảo vệ nội dung, ô này sẽ mở ứng dụng để bạn xác nhận.
- Trước khi gỡ ứng dụng hoặc thu hồi quyền Root, tắt đóng băng và tường lửa, chuyển sang Non-Root và kiểm tra trạng thái. Nếu từng dùng bản cũ không ghi dấu đóng băng, có thể cần nút mở khóa khẩn cấp. Thao tác khẩn cấp tác động tới tất cả gói TikTok/Douyin của user 0.
- Xem [kịch bản kiểm tra trên Android](docs/DEVICE_CHECKS.md) để kiểm chứng trên thiết bị.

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
# Chạy toàn bộ unit tests
./gradlew :core:model:test :core:policy:test :core:data:testDebugUnitTest :xposed:testDebugUnitTest :app:testDebugUnitTest

# Kiểm tra Android Lint và shell script (sh hoặc Git Bash)
./gradlew :app:lintDebug
sh magisk-module/src/test/hosts_test.sh

# Build Debug APK, Release APK (R8) và Magisk/KernelSU ZIP
./gradlew :app:assembleDebug :app:assembleRelease :magisk-module:packageMagiskModule
python3 magisk-module/src/test/verify_package.py
```

Đầu ra:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk` (khi có `keystore.properties` hoặc biến môi trường `MONOFOCUS_KEYSTORE_PATH`, `MONOFOCUS_STORE_PASSWORD`, `MONOFOCUS_KEY_ALIAS`, `MONOFOCUS_KEY_PASSWORD`)
- `magisk-module/build/outputs/MonoFocus-Root-Module.zip` (tự động nhúng `apk/MonoFocus.apk` từ `:app:assembleRelease`)

> **Ký số Release trên GitHub Actions:** tạo các Repository Secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD` để CI tự ký APK và nhúng vào module ZIP.

## Tài liệu & Giấy phép

- [Kiến trúc & Kế hoạch Triển khai](docs/PLAN.md)
- Giấy phép: xem [LICENSE](LICENSE)
