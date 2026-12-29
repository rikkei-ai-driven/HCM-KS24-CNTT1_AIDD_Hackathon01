# CarGo — AIDD Hackathon 01, đề 06

Ứng dụng quản lý thuê xe: Java 17/Spring Boot, MySQL, React/Vite. Đặc tả ở `docs/SPEC.md`; prompt và kế hoạch phối hợp agent ở `docs/`.

## Chạy trên Windows

1. Cài Java 17, Node.js 18+ và MySQL 8 theo yêu cầu đề. Máy thực hiện hiện có MySQL 9.2; kết quả kiểm thử ghi đúng phiên bản này.
2. Trong `cargo-rental/`, sao chép `.env.example` thành `.env` nếu chưa có; sửa DB_URL/DB_USERNAME/DB_PASSWORD đúng máy. Giữ `CARGO_TODAY=2026-12-18`. Không commit `.env`.
3. Khi backend đang dừng, nạp `database/init.sql` bằng MySQL client. Lưu ý script gốc xóa và tạo lại toàn bộ `cargo_db`; chỉ chạy với CSDL dành cho bài tập.

```powershell
# Trong cargo-rental/, với mysql.exe đã có trong PATH:
Get-Content database/init.sql | mysql -u root -p
```

4. Khởi động backend từ đúng thư mục để đọc `.env`:

```powershell
cd cargo-rental/backend
.\gradlew.bat bootRun
```

5. Trong terminal khác:

```powershell
cd cargo-rental/frontend
npm ci
npm run dev
```

Mở http://localhost:5173. Backend ở http://localhost:8080; `/api/health` phải trả ngày 2026-12-18. Hibernate tự tạo bảng lịch sử mới, vì vậy vẫn chạy được với `init.sql` gốc. Schema tham khảo riêng ở `database/booking_extensions.sql`.

## Kiểm chứng

```powershell
# Trong cargo-rental/backend:
.\gradlew.bat test
# Trong cargo-rental/frontend:
npm run build
# Từ thư mục starter-kit, backend đang chạy với seed gốc riêng cho kiểm thử:
node scripts/verify-api.mjs 1
node scripts/verify-api.mjs 2
node scripts/verify-api.mjs 3
# Khởi động lại backend để kiểm lịch sử bền vững, sau đó:
node scripts/verify-api.mjs 4
```

Các bước API thay đổi dữ liệu và phải chạy đúng thứ tự một lần trên cùng bản seed. Không chạy trên dữ liệu cần giữ. Kết quả JSON thật được ghi trong `evidence/`; `submission.md` tóm tắt bằng chứng và ba lỗi của mã agent mẫu.

## API bổ sung

- GET `/api/bookings`: `status`, `carType`, `page` (từ 1), `size` (1–50).
- POST `/api/bookings/{id}/pickup`.
- POST `/api/bookings/{id}/extend`: `{ "extraDays": 3 }`.
- GET `/api/bookings/{id}`: đơn và lịch sử gia hạn.
- POST `/api/bookings/{id}/return`: `{ "kmDriven": 1029, "returnTime": "09:00" }`.
- GET `/api/reports/monthly?month=2026-11`.

Trả đúng ngày sau 18:00 tính một ngày trễ; đúng 18:00 chưa trễ. Nếu trả sau ngày kết thúc, chỉ tính chênh lệch ngày. Báo cáo dùng ngày trả thực tế và tổng tiền đã lưu.
