# Kiểm tra giao diện cần xác nhận thủ công

Trạng thái: **đã xác nhận một phần qua ảnh người dùng**: lọc loại/trạng thái, mở chi tiết và báo cáo tháng11 đúng. Ảnh POST lỗi403 đã dẫn tới việc tái hiện/sửa CORS cho127.0.0.1:5173. Sau sửa,16ca HTTP với Origin trình duyệt qua Vite đều PASS. Thao tác UI sau sửa và Console còn cần xác nhận; công cụ automation vẫn không có native pipe/browser host. Không suy diễn HTTP PASS thành thao tác UI PASS.

Ứng dụng phục vụ tại http://127.0.0.1:5173, backend dùng `.env` của máy. **Dữ liệu hiện tại đã được kiểm chứng sau sửa:** #1/#3 ON_TRIP; #8 hạn12-30, phí gia hạn4.600.000,1lần/1dòng lịch sử; #6 RETURNED tổng5.840.000; thêm một đơn thử `QA browser origin`. Tải lại trang để xem, tránh gia hạn #8 thêm7ngày lần nữa khi chỉ muốn xác nhận kết quả. Các ca dưới đây mô tả kết quả khi bắt đầu từ seed gốc, có thể dùng để đối chiếu.

1. Danh sách trang1 size5 có #1–5, trang5 có #21–22. Chọn loại xe và trạng thái, kiểm tổng sau lọc và phân trang.
2. Bấm Giao xe #1 hoặc #3: thành Đang thuê; #2 hoặc #10 hiển thị lỗi nghiệp vụ. Không có exception JavaScript chưa xử lý trong Console.
3. Mở Gia hạn/Lịch sử #8, nhập7 và Gia hạn: phí4.600.000, hạn12-30; tải lại và mở lịch sử vẫn thấy dòng này. #4 thêm2 bị chặn; thêm1 được.
4. Mở Trả xe #6, nhập1029km và09:00: tổng5.840.000, phí trễ1.500.000, vượt km116.000, dịch vụ224.000. Trạng thái đã trả và biểu mẫu thao tác không còn.
5. Chọn tháng2026-11, Xem báo cáo:4đơn, tổng19.916.000; đủ3loại. Tháng rỗng đủ3loại với0.
6. Tạo đơn mới ở lịch còn trống; kiểm báo lỗi khi lịch sát đơn giữ xe và giữ được một ngày vệ sinh.

Các kết quả HTTP tương ứng đã được kiểm chứng độc lập trong `evidence/`; checklist này dành riêng cho thao tác và Console chưa kiểm tra được.
