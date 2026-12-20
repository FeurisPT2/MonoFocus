# Giao diện MonoFocus

## Bố cục

Bốn mục điều hướng gồm Bảo vệ, Lịch, Thống kê và Cài đặt. Màn Bảo vệ đặt biểu đồ hôm nay phía trên công tắc tổng, hẹn giờ và lựa chọn từng nền tảng. Các màn còn lại dùng tiêu đề mô tả tác vụ. Nội dung chính rộng tối đa 680 dp, lề ngang 16 dp và khoảng cách 12 dp giữa các nhóm.

## Màu sắc và chữ

- Nền sáng #F5FAF7 và nền tối #0B1010 đi cùng [logo tương ứng](docs/brand/README.md).
- Dùng #047857 trên nền sáng và #43E5A0 trên nền tối cho thao tác chính và trạng thái đang hoạt động. Cảnh báo dùng màu hổ phách, thao tác xóa dùng màu đỏ. Luôn có nhãn đi kèm.
- Biểu đồ dùng nền #112622 ở cả hai chế độ. Số lượt và cột đang chọn dùng màu bạc hà. Ngày được chọn hiện ở đầu biểu đồ.
- Dùng kiểu chữ từ MonoFocusTheme, số có độ rộng cố định cho thời gian và thống kê. Dùng tiêu đề nhóm thay cho đoạn mô tả dài.

## Hành vi

Chạm biểu đồ của trang Bảo vệ để xem hôm nay. Chọn một cột để lọc theo ngày. Chọn lại cột hoặc nhấn 7 ngày để xem toàn kỳ. Giữ các mục theo tuần có nhãn thời gian rõ ràng. Khi chưa có dữ liệu, giải thích khi nào biểu đồ sẽ xuất hiện. Với lựa chọn làm giảm bảo vệ, giữ nguyên xác nhận và đếm ngược.
