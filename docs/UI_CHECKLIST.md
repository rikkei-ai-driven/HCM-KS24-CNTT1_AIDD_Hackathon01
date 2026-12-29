# Kiểm tra giao diện cần xác nhận thủ công

Trạng thái: **chưa xác nhận bằng trình duyệt**. Công cụ automation trả `Computer Use native pipe is unavailable` và `The browser access host is unavailable` trong cả hai lần thử. Không suy diễn build/API PASS thành thao tác UI PASS.

Ứng dụng đang phục vụ tại http://127.0.0.1:5173, backend dùng cấu hình `.env` của máy và seed 22 đơn ban đầu. Các thao tác dưới đây làm thay đổi dữ liệu bài tập.

1. Danh sách trang1 size5 có #1–5, trang5 có #21–22. Chọn loại xe và trạng thái, kiểm tổng sau lọc và phân trang.
2. Bấm Giao xe #1 hoặc #3: thành Đang thuê; #2 hoặc #10 hiển thị lỗi nghiệp vụ. Không có exception JavaScript chưa xử lý trong Console.
3. Mở Gia hạn/Lịch sử #8, nhập7 và Gia hạn: phí4.600.000, hạn12-30; tải lại và mở lịch sử vẫn thấy dòng này. #4 thêm2 bị chặn; thêm1 được.
4. Mở Trả xe #6, nhập1029km và09:00: tổng5.840.000, phí trễ1.500.000, vượt km116.000, dịch vụ224.000. Trạng thái đã trả và biểu mẫu thao tác không còn.
5. Chọn tháng2026-11, Xem báo cáo:4đơn, tổng19.916.000; đủ3loại. Tháng rỗng đủ3loại với0.
6. Tạo đơn mới ở lịch còn trống; kiểm báo lỗi khi lịch sát đơn giữ xe và giữ được một ngày vệ sinh.

Các kết quả HTTP tương ứng đã được kiểm chứng độc lập trong `evidence/`; checklist này dành riêng cho thao tác và Console chưa kiểm tra được.
