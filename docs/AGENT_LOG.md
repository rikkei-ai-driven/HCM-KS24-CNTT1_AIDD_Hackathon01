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
