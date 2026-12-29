# Quy ước thực hiện đề 06

- Đọc `docs/SPEC.md`, `docs/PLAN.md` và mã hiện có trước khi sửa.
- Java 17, Spring Boot 3, MySQL, React/Vite; giữ cấu trúc starter và API tạo đơn hiện có.
- Tên mới dùng tiếng Anh có nghĩa. Không viết cứng ID, giá xe hoặc ngày nghiệp vụ; ngày lấy từ `CARGO_TODAY=2026-12-18`, không thay đổi cấu hình ngày.
- JSON lỗi phải có `error`; 400 dữ liệu sai, 404 không tồn tại, 409 sai trạng thái/quy tắc. Kiểm tra kiểu JSON thực, không ép chuỗi thành số nguyên.
- Chỉ BOOKED và ON_TRIP giữ xe; luôn chừa một ngày trống vệ sinh. Cập nhật gia hạn và lịch sử trong cùng transaction.
- Giữ `database/init.sql` và `sample-agent.diff` nguyên bản. Bảng lịch sử mới được Hibernate tạo khi khởi động với init gốc; có SQL schema riêng để đối chiếu.
- Không tạo lịch sử giả cho các lần gia hạn đã có trong seed, vì seed không cung cấp chi tiết từng lần.
- Tiền VND nguyên; dùng tính toán trung gian long/BigDecimal để tránh tràn và sai số; phí dịch vụ luôn làm tròn xuống hàng nghìn.
- Không commit `.env`, mật khẩu, log chứa bí mật, build, `.gradle`, node_modules hoặc dist.
- Mỗi bước có kiểm tra thực thi và báo rõ lệnh/kết quả. Không gọi kết quả dự kiến là bằng chứng chạy thật.
- Agent thực hiện chỉ sửa mã sản phẩm và test, không sửa submission hay tài liệu điều phối, không tự commit; báo từng mốc để người điều phối review/commit.
- Lệnh Git trong sandbox cần `git -c safe.directory=C:/Users/LENOVO/Desktop/hackathon/starter-kit ...`.
