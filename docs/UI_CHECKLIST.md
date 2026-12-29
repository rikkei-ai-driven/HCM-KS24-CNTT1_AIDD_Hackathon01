# Kiểm tra giao diện cần xác nhận thủ công

Trạng thái: **đã xác nhận UI sau sửa qua ảnh người dùng**: #1/#3 Đang thuê; #8 có hạn mới, phí và lịch sử đúng; #6 hiển thị đủ các khoản tiền và trạng thái Đã trả; tạo đơn #24 thành công. Lọc loại/trạng thái và báo cáo tháng 11 đúng ở các ảnh trước. Mô tả từng ảnh tại `evidence/ui-user-verification.md`. Công cụ automation vẫn không có native pipe/browser host; kết quả này dựa trên ảnh người dùng gửi.

Console chưa được xác nhận hoàn toàn: ảnh đang có 8 Issues (1 đỏ, 7 thông tin) và 2 mục bị ẩn; phần đang hiển thị không có stack trace lỗi ứng dụng. Cần mở nội dung Issues và mục bị ẩn để phân loại, không coi chỉ báo Issues là bằng chứng chắc chắn có exception JavaScript.

Ứng dụng phục vụ tại http://127.0.0.1:5173, backend dùng `.env` của máy. **Dữ liệu hiện tại đã được kiểm chứng sau sửa:** #1/#3 ON_TRIP; #8 hạn12-30, phí gia hạn4.600.000,1lần/1dòng lịch sử; #6 RETURNED tổng5.840.000; thêm một đơn thử `QA browser origin`. Tải lại trang để xem, tránh gia hạn #8 thêm7ngày lần nữa khi chỉ muốn xác nhận kết quả. Các ca dưới đây mô tả kết quả khi bắt đầu từ seed gốc, có thể dùng để đối chiếu.

1. Danh sách trang1 size5 có #1–5, trang5 có #21–22. Chọn loại xe và trạng thái, kiểm tổng sau lọc và phân trang.
2. Bấm Giao xe #1 hoặc #3: thành Đang thuê; #2 hoặc #10 hiển thị lỗi nghiệp vụ. Không có exception JavaScript chưa xử lý trong Console.
3. Mở Gia hạn/Lịch sử #8, nhập7 và Gia hạn: phí4.600.000, hạn12-30; tải lại và mở lịch sử vẫn thấy dòng này. #4 thêm2 bị chặn; thêm1 được.
4. Mở Trả xe #6, nhập1029km và09:00: tổng5.840.000, phí trễ1.500.000, vượt km116.000, dịch vụ224.000. Trạng thái đã trả và biểu mẫu thao tác không còn.
5. Chọn tháng2026-11, Xem báo cáo:4đơn, tổng19.916.000; đủ3loại. Tháng rỗng đủ3loại với0.
6. Tạo đơn mới ở lịch còn trống; kiểm báo lỗi khi lịch sát đơn giữ xe và giữ được một ngày vệ sinh.

Các kết quả HTTP tương ứng đã được kiểm chứng độc lập trong `evidence/`. Ảnh UI hiện đã xác nhận các kết quả thành công nêu trên; thao tác lỗi trùng lịch trên UI và nội dung Console còn chưa quan sát đầy đủ.
