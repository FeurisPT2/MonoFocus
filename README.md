# MonoFocus

Ứng dụng Android chặn triệt để **YouTube Shorts**, **TikTok (App + Web + DNS)** và **Facebook Reels**, phân phối dưới dạng **APK Hybrid** (hỗ trợ cả **Non-root** lẫn **Root/LSPosed**) kèm **Magisk / KernelSU Module ZIP**.

## Tính năng cốt lõi

- **Chặn đa tầng:**
  - **Non-root:** `AccessibilityService` (đá khỏi YouTube Shorts & Facebook Reels, chặn mở app TikTok & URL trên trình duyệt) + Local DNS-Filter `VpnService` siêu nhẹ chặn domain TikTok.
  - **Root / LSPosed / Magisk-KSU:** Hook trực tiếp YouTube, Facebook, TikTok qua LSPosed + tùy chọn `pm suspend` + Magisk/KernelSU systemless hosts chặn domain TikTok không chiếm slot VPN.
- **Lịch trình linh hoạt:** Chặn 24/7 hoặc theo khung giờ & các ngày trong tuần cho từng nền tảng.
- **Thống kê trực quan:** Đếm số lần chặn theo nền tảng, cơ chế và biểu đồ 7 ngày.
- **Giao diện tối giản:** Kotlin + Jetpack Compose (Material 3).

## Tài liệu

- [Kiến trúc & Kế hoạch Triển khai](docs/PLAN.md)