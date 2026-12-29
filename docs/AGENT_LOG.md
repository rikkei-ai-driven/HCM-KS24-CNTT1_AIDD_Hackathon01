# Nhật ký giao việc và kiểm tra

Ngày thực hiện: 2026-12-29. Một agent thực hiện, một người điều phối review và chạy kiểm chứng độc lập.

## Chuẩn bị
- Đọc đề người dùng cung cấp, service/controller/entity, giao diện, SQL và sample-agent.diff.
- Commit starter nguyên bản `64dddbc`.
- Viết và commit AGENTS/SPEC/PLAN/IMPLEMENTER_PROMPT ở `6e3426e`, rồi mới giao agent sửa sản phẩm.
- Chọn quy tắc trả đúng ngày sau 18:00 tính một ngày trễ; đặc tả có câu hỏi, quyết định, lý do và ca biên.

## Lượt 1: phân trang, lọc và giao xe
- Prompt: làm riêng bước1, đọc source, không commit, không sửa submission/seed/diff/.env. Xử lý page rất lớn và kiểm kiểu; bổ sung test và UI.
- Agent báo hoàn tất; điều phối đọc code và xác nhận BigInteger tránh tràn page, lọc trước đếm/phân trang, pickup dùng TODAY-startDate.
- Điều phối tự gọi API trên backend/isolated MySQL thật: 21/21 ca PASS, JSON ở `evidence/api-stage-1.json`.
- Điều phối chạy build frontend: sandbox chặn esbuild đọc thư mục; chạy lại qua quyền được duyệt, build thành công.
- Commit mốc `0b2287c` rồi mới giao bước2.

## Lượt 2: gia hạn và lịch sử
- Prompt: transaction đơn+lịch sử, JSON integer nghiêm ngặt, phí bậc1/2/3+, detail API và UI; schema riêng, không bịa lịch sử seed; xử lý tiền trung gian long.
- Phản hồi thêm: đặt label cho trường nhập, giữ bố cục hiện có và thống nhất dạng báo cáo để kiểm chứng.
- Điều phối tự chạy18 ca HTTP trên MySQL thật:18/18 PASS, gồm lỗi không đổi đơn, phí1/2/7ngày, bỏ qua đơn CANCELLED và đọc lịch sử. Commit `52489f8` rồi mới giao bước3.

## Lượt 3: trả xe và báo cáo
- Prompt: JSON km/giờ nghiêm ngặt, quy tắc18:00 đã chốt, đủ phí trả xe, report theo returned_date và tổng lưu sẵn, UI đầy đủ; test dùng thêm giá/ngày khác seed và tổng tiền lớn.
- Điều phối đọc code tính phí/report; agent chạy `gradlew clean test --no-daemon`:72 ca không lỗi. Điều phối đối chiếu XML kết quả4lớp test và lưu stdout trong `evidence/backend-tests.txt`.
- Điều phối tự chạy23 ca HTTP trả xe/report, tất cả PASS; commit `3c558cf`. Khởi động lại backend, chạy thêm10ca gồm2ranh18:00/18:01 và lịch sử sau restart, tất cả PASS. Tổng cộng72 ca HTTP độc lập.
- Điều phối tự build frontend thành công, kiểm7đường dẫn frontend/proxy thành công trên backend dùng `.env` của máy với seed mới.
- Review cuối của agent chỉ đọc: không phát hiện thiếu yêu cầu so với SPEC; không dùng nhận xét này thay bằng chứng thực thi.
- Không kiểm tra UI/Console trực tiếp được: native pipe và browser host đều không khả dụng qua2lần gọi. Ghi rõ ở submission và `docs/UI_CHECKLIST.md`.
- Không sửa `sample-agent.diff`, `database/init.sql`, ngày hệ thống hoặc commit bí mật/build/dependencies. MySQL test dùng9.2có sẵn, chưa xác nhận trực tiếp8.

## Lượt bổ sung: phản hồi UI và lỗi CORS
- Người dùng gửi7ảnh: lọc và báo cáo tháng11 đúng, nhưng POST403 và biểu mẫu chỉ loading rồi không đổi dữ liệu.
- Điều phối tái hiện có/không Origin qua Vite, xác nhận127.0.0.1:5173 chưa nằm trong allowedOrigins của starter. Các kiểm HTTP cũ không gửi Origin nên đã bỏ sót.
- Giao lại cùng agent: sửa đúng danh sách origin, thêm MVC test dùng CorsConfig thật, kiểm cả POST/OPTIONS và nguồn bị từ chối; không nới wildcard, không thay nghiệp vụ.
- Agent hoàn tất,78tests PASS; điều phối đối chiếu XML, review diff và khởi động lại backend.
- Điều phối thêm thông báo sticky/role alert-status, build frontend PASS và tự chạy16ca HTTP qua Vite với Origin trình duyệt. CSDL chính đã lưu giao #1/#3, gia hạn #8, trả #6 và một đơn tạo thử; xác nhận thêm bằng SELECT MySQL.
- Bằng chứng mới ở `evidence/browser-origin.json`, `mysql-after-cors-fix.txt`, `backend-tests-cors-fix.json`, `frontend-build-cors-fix.txt`. UI/Console sau sửa chưa tự thao tác được; người dùng có thể tải lại xem các kết quả đã lưu.
- Người dùng gửi tiếp 5 ảnh sau sửa: xác nhận UI #1/#3 Đang thuê, #8 lịch sử/phí/hạn mới đúng, #6 đủ khoản thanh toán đúng và tạo đơn #24 thành công. Điều phối ghi quan sát tại `evidence/ui-user-verification.md`; chưa kết luận Console sạch vì ảnh còn chỉ báo Issues và mục ẩn. Không thay đổi mã hay chạy lại bộ kiểm thử cho cập nhật bằng chứng này.
