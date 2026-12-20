# Kiểm tra MonoFocus 0.3.0 trên Android

Các bước dưới đây cần thiết bị thử nghiệm. Kiểm thử JVM và kiểm tra gói cài đặt không xác nhận hành vi của ứng dụng bên thứ ba, VPN hay Root trên thiết bị cụ thể.

## Trước khi thử

- Dùng thiết bị hoặc hồ sơ thử nghiệm. Ghi lại trạng thái VPN, DNS riêng, quyền Trợ năng và các gói đang bị đóng băng để khôi phục sau khi thử.
- Dùng APK đã ký cùng khóa với bản trước nếu kiểm tra nâng cấp. Kiểm tra lại các lịch và lượt chặn cũ sau khi cập nhật.
- Với máy Non-Root, chọn **Engine → Mở Accessibility**. Kiểm tra phần mô tả trước khi bật. Chỉ bật Local DNS VPN khi có thể ngắt VPN khác.
- Với máy Root, thử từng lớp riêng. Để tùy chọn đóng băng tắt cho tới bước cuối.

## Bảo vệ và lịch

| Thao tác | Kết quả cần kiểm tra |
| --- | --- |
| Mở YouTube Home, tìm kiếm có kệ Shorts, sau đó mở trình phát Shorts | Cho phép Home và tìm kiếm. Quay về Home hoặc thoát khi vào trình phát. |
| Xem bảng tin Facebook có kệ Reels, sau đó mở một thước phim | Cho phép bảng tin. Thoát khỏi trình xem Reels. Kiểm tra cả Facebook Lite nếu có. |
| Gõ đường dẫn Shorts trong ô tìm kiếm và trong thanh địa chỉ, sau đó mở trang | Không phản ứng khi đang nhập. Sau điều hướng, chặn trang Shorts và giữ nguyên trang video thường. |
| Mở TikTok, TikTok Lite hoặc Douyin khi chặn đang bật | Trợ năng đưa về màn hình chính, hoặc hook đóng hoạt động. |
| Tạo lịch hôm nay, lưu lần đầu không chuyển chế độ, sau đó sửa và chọn chuyển sang Lịch | Lần đầu giữ nguyên 24/7 hoặc Tắt và có nhắc. Lần sau chỉ những nền tảng đã chọn áp dụng lịch. |
| Tạo hai lịch chồng nhau và một lịch qua đêm | Mốc mở lại là cuối khoảng liên tục. Sau nửa đêm áp dụng theo ngày bắt đầu. |
| Tắt mọi quy tắc khi đang chọn Lịch | Có cảnh báo thiếu lịch, không chặn theo lịch. |
| Bắt đầu phiên tập trung ngoài lịch, rồi thử phiên nghỉ cho riêng TikTok | Chỉ nền tảng đã chọn bị ghi đè. Xoay máy, mở lại ứng dụng và chờ hết giờ. Kiểm tra cả khi video vẫn mở. |
| Bật Strict Mode trong giờ chặn, thử đổi sang lịch trống, xóa lịch, giảm thời gian chờ và nhấn ô Cài đặt nhanh | Không giảm bảo vệ ngay. Hủy hộp thoại phải giữ cấu hình cũ. Khi xác nhận phải chờ đủ thời gian và nhập đúng cụm từ. |
| Thu hồi quyền báo thức chính xác rồi khởi động lại máy và mở khóa | Ứng dụng không gặp lỗi. Kiểm tra cảnh báo, trạng thái sau mở khóa và khả năng đặt lại báo thức khi cấp quyền. |

## VPN, thống kê và quyền riêng tư

1. Bật bộ lọc rồi chuyển giữa Wi-Fi và mạng di động. Kiểm tra phân giải tên miền thường và tên miền TikTok trên mạng IPv4, IPv6 nếu có. Thử từ chối yêu cầu VPN, ngắt VPN từ cài đặt hệ thống và bật lại. Quan sát cảnh báo khi bật DNS riêng.
2. Thử chặn liên tiếp một nền tảng trong khoảng gộp và thử một nền tảng khác. Đối chiếu số lượt của ngày, phân bổ theo cơ chế và nhật ký. Chuyển múi giờ và kiểm tra mốc ngày mới.
3. Xuất CSV ra tệp thử. Kiểm tra ba cột `timestamp_utc,target,mechanism` và đối chiếu tổng lượt. Hủy chọn tệp không được làm mất lịch sử.
4. Dùng dữ liệu giả có email, số điện thoại, URL và văn bản tự do. Kiểm tra bản xem trước chẩn đoán trong Engine trước khi dùng sao chép hay chia sẻ.

## Root và LSPosed

1. Chỉ chọn một gói trong phạm vi LSPosed, khởi động lại gói đó, rồi thử thêm một gói ngoài phạm vi. Khi bật Trợ năng, gói ngoài phạm vi vẫn phải được bảo vệ. Kiểm tra thống kê LSPosed trên Android 11 trở lên vì giới hạn hiển thị gói có thể làm mất báo cáo.
2. Bật và tắt Hosts liên tiếp. Xác nhận không tích lũy dòng trống, chỉ có tối đa một khối MonoFocus và các mục hosts khác vẫn nguyên vẹn. Thử lại sau khởi động máy.
3. Bật tường lửa cho TikTok rồi chuyển sang Non-Root. Kiểm tra mạng của ứng dụng khác và trạng thái khôi phục của TikTok.
4. Nếu cần thử đóng băng, chỉ dùng gói thử thuộc user 0 và chưa bị ứng dụng khác đóng băng. Kiểm tra kết thúc lịch, nút mở khóa khẩn cấp và thông báo lỗi khi mất Root. Không gỡ khi còn gói bị đóng băng.
5. Kết thúc bằng cách tắt các tùy chọn Root, kiểm tra đã mở khóa, trở về Non-Root và khôi phục cấu hình mạng ban đầu.
