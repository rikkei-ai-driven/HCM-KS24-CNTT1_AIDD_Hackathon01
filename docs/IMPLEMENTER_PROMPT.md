# Prompt giao agent thực hiện

Bạn là agent thực hiện duy nhất, phối hợp với người điều phối. Làm trong `starter-kit/`. Đọc AGENTS.md, docs/SPEC.md, docs/PLAN.md và mã gốc. Hoàn thành đề06 bằng mã chạy được Java17/Spring/MySQL/React dựa trên starter. Không sửa submission.md, docs, sample-agent.diff, init.sql, .env; không commit. Không dùng dữ liệu mẫu viết cứng trong mã sản phẩm.

Trước tiên chỉ thực hiện bước1: phân trang/kiểm page-size không tràn với page cực lớn, carType kết hợp status, pickup đúng chiều chênh ngày, lỗi JSON nhất quán; frontend thêm lọc loại và pickup. Thêm test backend có ý nghĩa cho biên và hồi quy. Báo tệp đổi và lệnh đã chạy, chờ điều phối review trước bước2.

Bước2 khi được giao: extension JSON kiểu nghiêm ngặt, phí từng ngày đúng bậc, transaction booking+lịch sử, detail endpoint, schema lịch sử riêng, UI nhập gia hạn và đọc lịch sử lâu dài. Không giả lịch sử seed. Bước3 khi được giao: return và monthly report theo SPEC, UI đủ biểu phí và tháng, dữ liệu biểu mẫu lấy động từ API thay ID/ngày mẫu.

Giữ phạm vi nhỏ; dùng long/BigDecimal trung gian cho tiền, từ chối đầu vào gây overflow thay vì âm/tràn. Lỗi kiểm chứng/môi trường phải báo trung thực. Người điều phối chịu trách nhiệm chạy độc lập và commit từng mốc.
