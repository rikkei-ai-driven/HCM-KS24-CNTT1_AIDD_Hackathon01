# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 06
- **Họ và tên:** Nguyễn Đại Phát
- **Lớp:** HCM-KS24-CNTT1
- **Link repository GitHub:** https://github.com/rikkei-ai-driven/HCM-KS24-CNTT1_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** OpenJDK 17.0.20.1 (Temurin), Node.js v20.19.0
- **MySQL kiểm thử:** MySQL Community 9.2.0 có sẵn trên máy (chưa kiểm thử trực tiếp MySQL 8 theo môi trường đề).

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp trả xe muộn vài giờ (mục 4.3):

```text
AGENTS.md: quy ước cho agent, bảo toàn seed và bí mật, kiểm kiểu dữ liệu và tiền.
docs/SPEC.md: đặc tả, biên, ngoài phạm vi. Mục "Quyết định trả muộn vài giờ":
trả đúng endDate sau 18:00 tính 1 ngày trễ; đúng 18:00 không trễ.
docs/PLAN.md: chia bước, vai trò, cách kiểm.
docs/IMPLEMENTER_PROMPT.md: prompt giao agent theo từng mốc.
Tài liệu được commit 6e3426e trước khi giao agent sửa mã chức năng.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Phân trang, lọc theo loại xe, giao xe)

Người điều phối tự gọi HTTP tới Spring Boot kết nối MySQL thật, seed gốc 22 đơn. Kiểm tra trước các thao tác thay đổi dữ liệu.

Lệnh: `node scripts/verify-api.mjs 1`. Kết quả chi tiết giữ nguyên trong `evidence/api-stage-1.json` (21 ca).

| Ca kiểm | Đầu vào | HTTP | Kết quả thực tế |
|---|---|---|---|
| health fixed today | `GET /api/health` | 200 | PASS; {"ok":true,"today":"2026-12-18"} |
| first page | `GET /api/bookings?page=1&size=5` | 200 | PASS; {"ids":[1,2,3,4,5],"page":1,"totalItems":22,"totalPages":5} |
| last page | `GET /api/bookings?page=5&size=5` | 200 | PASS; {"ids":[21,22],"page":5,"totalItems":22,"totalPages":5} |
| invalid page=0 | `GET /api/bookings?page=0` | 400 | PASS; page must be a positive integer |
| invalid page=1.5 | `GET /api/bookings?page=1.5` | 400 | PASS; page must be a positive integer |
| invalid page= | `GET /api/bookings?page=` | 400 | PASS; page must be a positive integer |
| invalid size=0 | `GET /api/bookings?size=0` | 400 | PASS; size must be a positive integer |
| invalid size=51 | `GET /api/bookings?size=51` | 400 | PASS; size must be between 1 and 50 |
| invalid size=1.5 | `GET /api/bookings?size=1.5` | 400 | PASS; size must be a positive integer |
| invalid size=abc | `GET /api/bookings?size=abc` | 400 | PASS; size must be a positive integer |
| invalid carType=VAN | `GET /api/bookings?carType=VAN` | 400 | PASS; Invalid carType filter |
| empty page 9999 | `GET /api/bookings?page=9999&size=5` | 200 | PASS; {"ids":[],"page":9999,"totalItems":22,"totalPages":5} |
| empty page 999999999999999999999999999999999999999999 | `GET /api/bookings?page=999999999999999999999999999999999999999999&size=5` | 200 | PASS; {"ids":[],"page":1e+42,"totalItems":22,"totalPages":5} |
| combined filter | `GET /api/bookings?status=BOOKED&carType=SEDAN&page=1&size=5` | 200 | PASS; {"ids":[1,2,3,12],"page":1,"totalItems":4,"totalPages":1} |
| pickup 2 expects 409 | `POST /api/bookings/2/pickup` | 409 | PASS; Pick-up is allowed on the start date or the following day |
| pickup 10 expects 409 | `POST /api/bookings/10/pickup` | 409 | PASS; Pick-up is allowed on the start date or the following day |
| pickup 6 expects 409 | `POST /api/bookings/6/pickup` | 409 | PASS; Only BOOKED bookings can be picked up |
| pickup 999999 expects 404 | `POST /api/bookings/999999/pickup` | 404 | PASS; Booking not found |
| pickup 1 expects 200 | `POST /api/bookings/1/pickup` | 200 | PASS; {"id":1,"status":"ON_TRIP","endDate":"2026-12-20","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0} |
| pickup 3 expects 200 | `POST /api/bookings/3/pickup` | 200 | PASS; {"id":3,"status":"ON_TRIP","endDate":"2026-12-20","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0} |
| pickup 1 expects 409 | `POST /api/bookings/1/pickup` | 409 | PASS; Only BOOKED bookings can be picked up |

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Chạy tiếp trên dữ liệu bước1; kiểm lỗi không làm đổi đơn, phí 1/2/7 ngày và đọc lịch sử độc lập.

Lệnh: `node scripts/verify-api.mjs 2`. Kết quả chi tiết giữ nguyên trong `evidence/api-stage-2.json` (18 ca).

| Ca kiểm | Đầu vào | HTTP | Kết quả thực tế |
|---|---|---|---|
| invalid extraDays {} | `POST /api/bookings/8/extend; body={}` | 400 | PASS; extraDays must be a JSON integer between 1 and 10 |
| invalid extraDays {"extraDays":null} | `POST /api/bookings/8/extend; body={"extraDays":null}` | 400 | PASS; extraDays must be a JSON integer between 1 and 10 |
| invalid extraDays {"extraDays":0} | `POST /api/bookings/8/extend; body={"extraDays":0}` | 400 | PASS; extraDays must be a JSON integer between 1 and 10 |
| invalid extraDays {"extraDays":11} | `POST /api/bookings/8/extend; body={"extraDays":11}` | 400 | PASS; extraDays must be a JSON integer between 1 and 10 |
| invalid extraDays {"extraDays":2.5} | `POST /api/bookings/8/extend; body={"extraDays":2.5}` | 400 | PASS; extraDays must be a JSON integer between 1 and 10 |
| invalid extraDays {"extraDays":"3"} | `POST /api/bookings/8/extend; body={"extraDays":"3"}` | 400 | PASS; extraDays must be a JSON integer between 1 and 10 |
| invalid extraDays {"extraDays":true} | `POST /api/bookings/8/extend; body={"extraDays":true}` | 400 | PASS; extraDays must be a JSON integer between 1 and 10 |
| extension rejected 999999 | `POST /api/bookings/999999/extend; body={"extraDays":1}` | 404 | PASS; Booking not found |
| extension rejected 9 | `POST /api/bookings/9/extend; body={"extraDays":1}` | 409 | PASS; Maximum of 3 extensions reached |
| extension rejected 6 | `POST /api/bookings/6/extend; body={"extraDays":1}` | 409 | PASS; Booking is overdue; return the car instead |
| extension rejected 11 | `POST /api/bookings/11/extend; body={"extraDays":1}` | 409 | PASS; Only BOOKED or ON_TRIP bookings can be extended |
| extension rejected 15 | `POST /api/bookings/15/extend; body={"extraDays":1}` | 409 | PASS; Only BOOKED or ON_TRIP bookings can be extended |
| extension rejected 4 | `POST /api/bookings/4/extend; body={"extraDays":2}` | 409 | PASS; Extension needs one free cleaning day before another booking |
| failed extension unchanged | `GET /api/bookings/4` | 200 | PASS; {"id":4,"status":"ON_TRIP","endDate":"2026-12-18","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0,"historyRows":0} |
| extension 7 days | `POST /api/bookings/8/extend; body={"extraDays":7}` | 200 | PASS; {"id":8,"status":"BOOKED","endDate":"2026-12-30","extensionCount":1,"extensionFee":4600000,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0,"fee":4600000,"historyRows":1} |
| extension 1 day | `POST /api/bookings/4/extend; body={"extraDays":1}` | 200 | PASS; {"id":4,"status":"ON_TRIP","endDate":"2026-12-19","extensionCount":1,"extensionFee":1200000,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0,"fee":1200000,"historyRows":1} |
| extension 2 days cancelled booking ignored | `POST /api/bookings/14/extend; body={"extraDays":2}` | 200 | PASS; {"id":14,"status":"BOOKED","endDate":"2026-12-25","extensionCount":1,"extensionFee":2600000,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0,"fee":2600000,"historyRows":1} |
| history read independently | `GET /api/bookings/8` | 200 | PASS; {"id":8,"status":"BOOKED","endDate":"2026-12-30","extensionCount":1,"extensionFee":4600000,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0,"historyRows":1} |

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả xe và báo cáo)

Chạy tiếp sau gia hạn. Khởi động lại backend giữa stage3 và stage4 để đọc lại lịch sử MySQL. Stage4 tạo hai đơn kiểm tra 18:00 và 18:01 bằng API, không sửa dữ liệu seed bằng SQL.

Lệnh: `node scripts/verify-api.mjs 3`, `node scripts/verify-api.mjs 4`. Kết quả chi tiết giữ nguyên trong `evidence/api-stage-3.json`, `evidence/api-stage-4.json` (33 ca).

| Ca kiểm | Đầu vào | HTTP | Kết quả thực tế |
|---|---|---|---|
| invalid return {} | `POST /api/bookings/6/return; body={}` | 400 | PASS; kmDriven must be a nonnegative JSON integer within supported range |
| invalid return {"kmDriven":-1,"returnTime":"09:00"} | `POST /api/bookings/6/return; body={"kmDriven":-1,"returnTime":"09:00"}` | 400 | PASS; kmDriven must be a nonnegative JSON integer within supported range |
| invalid return {"kmDriven":1.5,"returnTime":"09:00"} | `POST /api/bookings/6/return; body={"kmDriven":1.5,"returnTime":"09:00"}` | 400 | PASS; kmDriven must be a nonnegative JSON integer within supported range |
| invalid return {"kmDriven":"3","returnTime":"09:00"} | `POST /api/bookings/6/return; body={"kmDriven":"3","returnTime":"09:00"}` | 400 | PASS; kmDriven must be a nonnegative JSON integer within supported range |
| invalid return {"kmDriven":true,"returnTime":"09:00"} | `POST /api/bookings/6/return; body={"kmDriven":true,"returnTime":"09:00"}` | 400 | PASS; kmDriven must be a nonnegative JSON integer within supported range |
| invalid return {"kmDriven":0,"returnTime":"24:00"} | `POST /api/bookings/6/return; body={"kmDriven":0,"returnTime":"24:00"}` | 400 | PASS; returnTime must be a HH:mm string from 00:00 to 23:59 |
| invalid return {"kmDriven":0,"returnTime":"9:00"} | `POST /api/bookings/6/return; body={"kmDriven":0,"returnTime":"9:00"}` | 400 | PASS; returnTime must be a HH:mm string from 00:00 to 23:59 |
| invalid return {"kmDriven":0,"returnTime":null} | `POST /api/bookings/6/return; body={"kmDriven":0,"returnTime":null}` | 400 | PASS; returnTime must be a HH:mm string from 00:00 to 23:59 |
| return BOOKED rejected | `POST /api/bookings/2/return; body={"kmDriven":0,"returnTime":"09:00"}` | 409 | PASS; Only ON_TRIP bookings can be returned |
| return missing rejected | `POST /api/bookings/999999/return; body={"kmDriven":0,"returnTime":"09:00"}` | 404 | PASS; Booking not found |
| late and excess km exact fee | `POST /api/bookings/6/return; body={"kmDriven":1029,"returnTime":"09:00"}` | 200 | PASS; {"id":6,"status":"RETURNED","endDate":"2026-12-17","extensionCount":0,"extensionFee":0,"lateFee":1500000,"extraKmFee":116000,"serviceFee":224000,"totalAmount":5840000} |
| returned blocks pickup | `POST /api/bookings/6/pickup; body={"kmDriven":0,"returnTime":"09:00"}` | 409 | PASS; Only BOOKED bookings can be picked up |
| returned blocks extend | `POST /api/bookings/6/extend; body={"extraDays":1}` | 409 | PASS; Only BOOKED or ON_TRIP bookings can be extended |
| returned blocks return | `POST /api/bookings/6/return; body={"kmDriven":0,"returnTime":"09:00"}` | 409 | PASS; Only ON_TRIP bookings can be returned |
| early return includes extension fee | `POST /api/bookings/4/return; body={"kmDriven":0,"returnTime":"19:00"}` | 200 | PASS; {"id":4,"status":"RETURNED","endDate":"2026-12-19","extensionCount":1,"extensionFee":1200000,"lateFee":0,"extraKmFee":0,"serviceFee":240000,"totalAmount":6240000} |
| invalid month  | `GET /api/reports/monthly?month=` | 400 | PASS; month must be a valid YYYY-MM month |
| invalid month 2026-13 | `GET /api/reports/monthly?month=2026-13` | 400 | PASS; month must be a valid YYYY-MM month |
| invalid month 11-2026 | `GET /api/reports/monthly?month=11-2026` | 400 | PASS; month must be a valid YYYY-MM month |
| invalid month 2026-1 | `GET /api/reports/monthly?month=2026-1` | 400 | PASS; month must be a valid YYYY-MM month |
| missing month | `GET /api/reports/monthly` | 400 | PASS; month must be a valid YYYY-MM month |
| November report | `GET /api/reports/monthly?month=2026-11` | 200 | PASS; {"byCarType":[{"revenue":6812000,"count":2,"carType":"SEDAN"},{"revenue":10608000,"count":1,"carType":"SUV"},{"revenue":2496000,"count":1,"carType":"MPV"}],"month":"2026-11","totalRevenue":19916000,"totalBookings":4} |
| December uses returned date including November end date | `GET /api/reports/monthly?month=2026-12` | 200 | PASS; {"byCarType":[{"revenue":3900000,"count":1,"carType":"SEDAN"},{"revenue":16968000,"count":3,"carType":"SUV"},{"revenue":8580000,"count":1,"carType":"MPV"}],"month":"2026-12","totalRevenue":29448000,"totalBookings":5} |
| empty month all types | `GET /api/reports/monthly?month=2027-01` | 200 | PASS; {"byCarType":[{"revenue":0,"count":0,"carType":"SEDAN"},{"revenue":0,"count":0,"carType":"SUV"},{"revenue":0,"count":0,"carType":"MPV"}],"month":"2027-01","totalRevenue":0,"totalBookings":0} |
| create boundary booking 18:00 | `POST /api/bookings; body={"carId":5,"customerName":"QA return 18:00","startDate":"2026-12-18","endDate":"2026-12-18"}` | 201 | PASS; {"id":23,"status":"BOOKED","endDate":"2026-12-18","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0} |
| pickup boundary booking 18:00 | `POST /api/bookings/23/pickup` | 200 | PASS; {"id":23,"status":"ON_TRIP","endDate":"2026-12-18","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0} |
| return boundary 18:00 | `POST /api/bookings/23/return; body={"kmDriven":0,"returnTime":"18:00"}` | 200 | PASS; {"id":23,"status":"RETURNED","endDate":"2026-12-18","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":40000,"totalAmount":1040000} |
| create boundary booking 18:01 | `POST /api/bookings; body={"carId":5,"customerName":"QA return 18:01","startDate":"2026-12-18","endDate":"2026-12-18"}` | 201 | PASS; {"id":24,"status":"BOOKED","endDate":"2026-12-18","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0} |
| pickup boundary booking 18:01 | `POST /api/bookings/24/pickup` | 200 | PASS; {"id":24,"status":"ON_TRIP","endDate":"2026-12-18","extensionCount":0,"extensionFee":0,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0} |
| return boundary 18:01 | `POST /api/bookings/24/return; body={"kmDriven":0,"returnTime":"18:01"}` | 200 | PASS; {"id":24,"status":"RETURNED","endDate":"2026-12-18","extensionCount":0,"extensionFee":0,"lateFee":1500000,"extraKmFee":0,"serviceFee":100000,"totalAmount":2600000} |
| create adjacent existing booking rejected | `POST /api/bookings; body={"carId":5,"customerName":"QA cleaning conflict","startDate":"2026-12-19","endDate":"2026-12-19"}` | 409 | PASS; Car is booked too close to this period (one cleaning day is needed) |
| create past date rejected | `POST /api/bookings; body={"carId":5,"customerName":"QA invalid date","startDate":"2026-12-17","endDate":"2026-12-17"}` | 400 | PASS; startDate cannot be in the past |
| create missing name rejected | `POST /api/bookings; body={"carId":5,"customerName":"","startDate":"2027-02-01","endDate":"2027-02-01"}` | 400 | PASS; customerName is required |
| history persists after backend restart | `GET /api/bookings/8` | 200 | PASS; {"id":8,"status":"BOOKED","endDate":"2026-12-30","extensionCount":1,"extensionFee":4600000,"lateFee":0,"extraKmFee":0,"serviceFee":0,"totalAmount":0,"historyRows":1} |

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `percentForAddedDay(addedDays)` trong vòng lặp `for (int day = 1; day <= addedDays; day++)` | Dùng tổng số ngày cho mọi ngày. Đơn #8 giá 800.000, thêm 7 ngày bị tính cả 7 ngày ở mức 75% = 4.200.000, thiếu 400.000 so với 4.600.000. | Truyền `day` thay cho `addedDays`, hoặc tính `min(n,2)*rate + max(n-2,0)*rate*75/100` với số trung gian đủ lớn. |
| 2 | `ChronoUnit.DAYS.between(today, booking.getStartDate())` trong pickup | Đảo chiều hiệu ngày: TODAY 12-18, #3 bắt đầu 12-17 cho -1 và bị từ chối dù được phép; #2 bắt đầu 12-19 cho +1 và được giao sớm trái quy tắc. | Dùng `between(booking.getStartDate(), today)`, chỉ chấp nhận từ 0 đến 1. |
| 3 | `bookingRepository.findById(bookingId).get()` trong extend | Dữ liệu gốc chỉ có #1–22; gia hạn #23 khi chưa tạo đơn mới gây NoSuchElementException và HTTP 500 thay vì 404. | Dùng `orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"))` hoặc dùng chung hàm tìm đơn trả 404. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

- `gradlew.bat clean test --no-daemon`: BUILD SUCCESSFUL, 72 tests, 0 failures/errors; đã đối chiếu kết quả XML của 4 lớp test. Stdout ở `evidence/backend-tests.txt`.
- `npm run build`: thành công, Vite 5.4.21, 32 modules; stdout ở `evidence/frontend-build.txt`. Lần đầu bị sandbox chặn esbuild, chạy lại ngoài sandbox qua quyền được duyệt.
- Người điều phối tự chạy 72/72 ca HTTP đạt; thêm 7/7 đường dẫn frontend/proxy đạt bằng `node scripts/verify-frontend.mjs`, kết quả `evidence/frontend-proxy.json`.
- Backend khởi động từ `backend/` bằng gradlew và đọc `.env` thật thành công. Bộ 72 ca ban đầu thay đổi dữ liệu trên MySQL kiểm thử riêng, đã dừng sau khi kiểm; CSDL MySQL chính giữ seed 22 đơn đến khi kiểm tra bổ sung CORS bên dưới.
- **UI sau bản sửa đã được xác nhận qua ảnh người dùng:** #1/#3 Đang thuê; #8 có phí 4.600.000, hạn 2026-12-30 và đủ lịch sử; #6 Đã trả với các khoản phí/tổng 5.840.000 đúng; tạo đơn #24 có banner thành công. Lọc kết hợp và báo cáo tháng 11 đúng ở ảnh trước. Nội dung đối chiếu tại `evidence/ui-user-verification.md`. Console chưa xác nhận hoàn toàn vì còn Issues/mục bị ẩn; công cụ native pipe/browser host vẫn không khả dụng. Checklist tại `docs/UI_CHECKLIST.md`.
- Kết quả Git (snapshot sau commit tài liệu/bằng chứng, trước commit lưu snapshot) được lưu tại `evidence/git-state.txt`: `git log --oneline`, `git diff --stat 64dddbc HEAD`, `git status`.

Phạm vi thay đổi gồm API/DTO/service/entity/repository phục vụ đề, React, schema lịch sử riêng, test, tài liệu và bằng chứng. `sample-agent.diff` và `database/init.sql` giữ nguyên; không có tệp `.env`, build, `.gradle`, node_modules hay dist được track. Họ tên do người dùng cung cấp và đã được điền trong phiếu.

### Bổ sung: sửa lỗi 403 khi thao tác từ 127.0.0.1

Người dùng kiểm UI và gửi ảnh: GET/lọc/báo cáo hoạt động, POST giao xe/gia hạn/trả xe/tạo đơn trả403. Điều phối tái hiện qua Vite: `POST /api/bookings/999999/pickup` với Origin `http://localhost:5173` trả404 JSON, còn Origin `http://127.0.0.1:5173` trả403 `Invalid CORS request`. Bộ kiểm HTTP trước đó thiếu Origin của trình duyệt nên chưa phát hiện lỗi này.

Sửa `CorsConfig` cho phép đúng hai origin localhost và127.0.0.1 ở cổng5173. Thêm test MVC với cấu hình CORS thật cho POST/OPTIONS của cả4API; nguồn ngoài danh sách vẫn bị chặn. Thông báo UI dùng role alert/status và vị trí sticky để nhìn thấy khi đang cuộn xuống biểu mẫu.

- `gradlew.bat test --no-daemon`:78 tests,0 failures/errors; kết quả XML được trích tại `evidence/backend-tests-cors-fix.json`.
- `npm run build`: PASS; stdout ở `evidence/frontend-build-cors-fix.txt`.
- `node scripts/verify-browser-origin.mjs`:16/16 ca PASS qua Vite, gửi Origin thật của trình duyệt; `evidence/browser-origin.json`. OPTIONS qua Vite trả204 hợp lệ; POST không còn bị403 ở hai origin được phép.
- Các thao tác xác nhận lần này thực hiện trên MySQL chính: #1/#3 thành ON_TRIP; #8 gia hạn7ngày tới2026-12-30, phí4.600.000 và1dòng lịch sử; #6 RETURNED với tổng5.840.000. Tạo thêm đơn thử `QA browser origin` ở2027-02-15–16, tiền thuê1.400.000. Không reset CSDL hoặc sửa seed.
- Truy vấn MySQL độc lập xác nhận dữ liệu lưu: `evidence/mysql-after-cors-fix.txt`. Báo cáo tháng11 vẫn4đơn và19.916.000.
