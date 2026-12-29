# Kế hoạch và phân vai

Người điều phối đọc đề/mã, viết đặc tả, giao prompt, review thay đổi, tự chạy kiểm chứng và ghi submission. Một agent thực hiện mã backend/MySQL/React và test theo từng bước, báo mốc; không tự tạo bằng chứng.

0. Lưu commit starter nguyên bản (đã tạo `64dddbc`), tài liệu này và AGENTS/SPEC trước khi giao việc.
1. Sửa phân trang, carType, pickup và UI tương ứng. Kiểm: trang đầu/cuối/quá lớn/sai tham số; lọc kết hợp; pickup thành công/sớm/muộn/sai trạng thái/404. Điều phối review, commit mốc.
2. Gia hạn và bảng lịch sử, detail API, UI. Kiểm: phí1/2/7 ngày, vệ sinh, lần4, quá hạn, kiểu JSON, không đổi dữ liệu khi lỗi, lịch sử sau reload. Điều phối review, commit mốc.
3. Trả xe và báo cáo, UI. Kiểm: tiền mẫu #6, ranh18:00/18:01, trả sớm/gia hạn, dữ liệu sai, trạng thái, báo cáo tháng và nhóm0. Điều phối review, commit mốc.
4. Điều phối tự chạy API với MySQL thật nếu truy cập được, build frontend và test backend; ghi lệnh/kết quả thật, phân biệt rõ phần chưa kiểm chứng. Đọc sample-agent.diff và ghi đúng3 lỗi, không áp dụng diff.
5. Kiểm diff --stat, gitignore, không thay init/sample, commit bằng chứng và bảo đảm working tree sạch. Thông tin họ tên/lớp/repository do người dùng điền; không tự bịa hoặc push khi chưa có thông tin repository.
