# Đặc tả CarGo — đề 06

## Nền tảng và phạm vi
TODAY lấy từ cấu hình, cố định 2026-12-18. Khoảng thuê tính cả hai đầu. Giữ tạo đơn: tên bắt buộc, xe tồn tại, ngày hợp lệ, bắt đầu không trước TODAY, tối đa 30 ngày cho kỳ gốc, rentalFee = số ngày × giá ngày. Chỉ BOOKED/ON_TRIP giữ xe; khoảng thuê cùng xe phải có ít nhất một ngày trống. Không làm đăng nhập, thanh toán, hủy đơn, quản lý xe, triển khai cloud hoặc thay đổi seed gốc.

## 4.1 Danh sách và giao xe
GET `/api/bookings?status=&carType=&page=1&size=10`: lọc trước khi phân trang, tăng dần ID; trả bookings/page/size/totalItems/totalPages. Trang bắt đầu 1, size 1–50. Tham số phân trang phải nguyên; page không có giới hạn trên, kể cả số rất lớn vẫn trả 200 rỗng nếu vượt trang cuối, không được tràn số. Chỉ bỏ tham số mới dùng mặc định; chuỗi rỗng cho page/size là 400. status/carType rỗng nghĩa là tất cả; loại khác SEDAN/SUV/MPV là 400.
POST `/api/bookings/{id}/pickup`: 404 nếu thiếu; chỉ BOOKED, chênh ngày TODAY-startDate trong [0,1], còn lại 409. Thành công trả `{booking}` ON_TRIP. UI có nút trên từng dòng BOOKED, cho biết lỗi từ API.

## 4.2 Gia hạn
POST `/api/bookings/{id}/extend`, body `{extraDays:3}`: extraDays phải JSON integer 1–10; thiếu/null/chuỗi/boolean/số thập phân đều 400. ID thiếu 404. Chỉ BOOKED/ON_TRIP, endDate >= TODAY, extensionCount < 3; vi phạm 409. endDate mới = cũ + extraDays. Đơn giữ cùng xe khác phải cách ít nhất một ngày trống; CANCELLED/RETURNED không chặn. Lỗi không làm đổi đơn/lịch sử.
Phí riêng từng lần = min(extraDays,2) × dailyRate + max(extraDays-2,0) × dailyRate × 75%. Nếu tỷ lệ tạo phần lẻ VND, làm tròn xuống tổng phí lần đó. rentalFee kỳ gốc giữ nguyên; cộng extensionFee, tăng extensionCount, cập nhật endDate.
Lịch sử MySQL gồm ID, booking_id, old_end_date, new_end_date, added_days, fee, created_at=TODAY. Ghi cùng transaction. Trả `{booking,fee,history}`. GET `/api/bookings/{id}` trả `{booking,history}`, sắp lịch sử tăng theo ID. UI nhập số ngày và xem lịch sử; tải lại vẫn đọc được. Lịch sử seed không có chi tiết thì hiển thị rõ chỉ các lần ghi nhận từ ứng dụng.

## 4.3 Trả xe
POST `/api/bookings/{id}/return`, body `{kmDriven:1029,returnTime:"09:00"}`. ID thiếu 404; chỉ ON_TRIP, khác 409. kmDriven bắt buộc JSON integer >=0, từ chối ép chuỗi/số lẻ/boolean. returnTime bắt buộc chuỗi đúng HH:mm, 00:00–23:59; dữ liệu sai 400.
Ngày trễ = max(TODAY-endDate,0), không xét giờ nếu TODAY khác endDate. lateFee = ngày trễ × dailyRate × 150%; phần lẻ VND nếu có làm tròn xuống tổng lateFee. Km miễn phí = (endDate-startDate+1) × 250, bao gồm gia hạn, không gồm ngày trễ. extraKmFee = max(kmDriven-km miễn phí,0) × 4000. subtotal = rentalFee + extensionFee + lateFee + extraKmFee; serviceFee = floor(subtotal × 4 / 100000) × 1000; totalAmount = subtotal+serviceFee. Không hoàn tiền khi trả sớm. Ghi đủ phí, km, returnedDate=TODAY, returnTime, RETURNED, trả `{booking}`. Sau đó giao/gia hạn/trả lại đều 409.

### Quyết định trả muộn vài giờ
- Câu hỏi: Trả đúng endDate nhưng sau 18:00 có tính thêm ngày trễ không?
- Quyết định: Có; sau 18:00 tính một ngày trễ với phí 150% giá ngày. Đúng 18:00 chưa trễ. Chỉ áp dụng khi TODAY=endDate; nếu đã sang ngày sau thì chỉ lấy chênh ngày.
- Lý do: Hạn trả là 18:00, cần một quy tắc rõ ràng và nhất quán để xử lý trả muộn.
- Ca kiểm: đơn #4 endDate 2026-12-18, giá 1.200.000, trả 18:00 và 0km thì lateFee=0; trả 18:01 thì lateFee=1.800.000, subtotal=6.600.000, serviceFee=264.000, totalAmount=6.864.000. Hai ca chạy bằng dữ liệu riêng hoặc reset được kiểm soát.

## Báo cáo tháng
GET `/api/reports/monthly?month=YYYY-MM`: bắt buộc đúng định dạng và tháng hợp lệ, thiếu/sai 400. Chỉ RETURNED với returned_date trong tháng, bỏ qua endDate. Trả month, byCarType (đủ SEDAN,SUV,MPV với count/revenue=0 nếu trống), totalBookings, totalRevenue. Cộng totalAmount đã lưu, không tính lại tiền từ seed. UI chọn tháng, bảng số đơn/doanh thu theo loại và tổng.

## Ca nghiệm thu trọng yếu
- Trang 1 size5 có #1–5; trang5 #21–22; page0, size0/51/1.5 sai; page9999 rỗng; lọc kết hợp đếm sau lọc.
- Giao #1/#3 được; #2 sớm, #10 muộn, #6 sai trạng thái, ID thiếu đều bị chặn đúng mã.
- #8 +7 phí4.600.000; #4 +1 được, +2 ban đầu bị chặn bởi #5; #9 lần4 bị chặn; #6 quá hạn; "3" và2.5 sai; CANCELLED không chặn xe; tải lại lịch sử.
- Trả #6 km1029 09:00: late1.500.000, extraKm116.000, service224.000, total5.840.000. Trả sớm không hoàn rentalFee; đủ extensionFee. Giờ24:00/9:00, km âm/lẻ/chuỗi sai.
- Báo cáo tháng11/12 đối chiếu returned_date, nhóm rỗng và tháng rỗng có số0; month2026-13 sai.
- Chức năng tạo đơn, chặn sát lịch và lọc trạng thái vẫn hoạt động. Build frontend và test backend phải chạy được.
