import { useEffect, useState } from "react";
import { createBooking, fetchBookings, fetchCars, fetchHealth, pickUpCar, fetchBookingDetail, extendBooking, returnCar, fetchMonthlyReport } from "./api/bookingsApi";

const INITIAL_FORM = {
  carId: "",
  customerName: "",
  startDate: "",
  endDate: "",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  ON_TRIP: "Đang thuê",
  RETURNED: "Đã trả xe",
  CANCELLED: "Đã huỷ",
};

const PAGE_SIZE = 5;

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [cars, setCars] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [pageInfo, setPageInfo] = useState({ page: 1, totalPages: 0, totalItems: 0 });
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", carType: "", page: 1 });
  const [banner, setBanner] = useState(null);
  const [pendingPickup, setPendingPickup] = useState(null);
  const [detail, setDetail] = useState(null);
  const [extraDays, setExtraDays] = useState("1");
  const [extending, setExtending] = useState(false);
  const [returnForm, setReturnForm] = useState({ kmDriven: "", returnTime: "18:00" });
  const [returning, setReturning] = useState(false);
  const [reportMonth, setReportMonth] = useState("");
  const [report, setReport] = useState(null);
  const [loadingReport, setLoadingReport] = useState(false);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, listData] = await Promise.all([
        fetchHealth(),
        fetchBookings({ ...nextFilters, size: PAGE_SIZE }),
      ]);
      setToday(healthData.today);
      setReportMonth((current) => current || healthData.today.slice(0, 7));
      setForm((current) => ({ ...current, startDate: current.startDate || healthData.today, endDate: current.endDate || healthData.today }));
      setBookings(listData.bookings);
      setPageInfo({ page: listData.page, totalPages: listData.totalPages, totalItems: listData.totalItems });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchCars()
      .then((data) => {
        setCars(data.cars);
        setForm((current) => ({ ...current, carId: current.carId || String(data.cars[0]?.id || "") }));
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, carId: Number(form.carId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm({ ...INITIAL_FORM, carId: String(cars[0]?.id || ""), startDate: today, endDate: today });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handlePickup(id) {
    setPendingPickup(id);
    try {
      await pickUpCar(id);
      if (detail?.booking.id === id) setDetail(await fetchBookingDetail(id));
      setBanner({ type: "ok", text: `Đã giao xe cho đơn #${id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setPendingPickup(null);
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value, page: 1 };
    setFilters(next);
    refreshList(next);
  }

  async function openDetail(id) {
    try {
      setDetail(await fetchBookingDetail(id));
      setExtraDays("1");
      setReturnForm({ kmDriven: "", returnTime: "18:00" });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleExtend(event) {
    event.preventDefault();
    const days = Number(extraDays);
    if (!Number.isInteger(days) || days < 1 || days > 10) {
      setBanner({ type: "err", text: "Số ngày gia hạn phải là số nguyên từ 1 đến 10" });
      return;
    }
    setExtending(true);
    try {
      const data = await extendBooking(detail.booking.id, days);
      setDetail(data);
      setBanner({ type: "ok", text: `Đã gia hạn đơn #${data.booking.id}, phí lần này ${money(data.fee)}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setExtending(false);
    }
  }

  function goToPage(page) {
    const next = { ...filters, page };
    setFilters(next);
    refreshList(next);
  }

  async function handleReturn(event) {
    event.preventDefault();
    const kmDriven = Number(returnForm.kmDriven);
    if (returnForm.kmDriven === "" || !Number.isSafeInteger(kmDriven) || kmDriven < 0) {
      setBanner({ type: "err", text: "Số km đã chạy phải là số nguyên không âm" });
      return;
    }
    setReturning(true);
    try {
      const data = await returnCar(detail.booking.id, { kmDriven, returnTime: returnForm.returnTime });
      setDetail((current) => ({ ...current, booking: data.booking }));
      setBanner({ type: "ok", text: `Đã trả xe đơn #${data.booking.id}, tổng thanh toán ${money(data.booking.totalAmount)}` });
      await refreshList();
      if (report) setReport(await fetchMonthlyReport(reportMonth));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setReturning(false);
    }
  }

  async function handleReport(event) {
    event.preventDefault();
    setLoadingReport(true);
    try {
      setReport(await fetchMonthlyReport(reportMonth));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setLoadingReport(false);
    }
  }

  return (
    <div>
      <h1>CarGo</h1>
      <div className="meta">Quản lý thuê xe tự lái · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`} role={banner.type === "err" ? "alert" : "status"}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê xe</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select aria-label="Xe thuê" value={form.carId} onChange={(e) => setForm({ ...form, carId: e.target.value })}>
            {cars.map((car) => (
              <option key={car.id} value={car.id}>
                {car.name} - {car.carType} ({money(car.dailyRate)}/ngày)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <label>
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select aria-label="Trạng thái đơn" value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select aria-label="Loại xe" value={filters.carType} onChange={(e) => changeFilter("carType", e.target.value)}>
            <option value="">Tất cả loại xe</option>
            {["SEDAN", "SUV", "MPV"].map((type) => <option key={type} value={type}>{type}</option>)}
          </select>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Xe</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê + gia hạn</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.car?.name}</td>
                <td>{booking.customerName}</td>
                <td>{booking.startDate} → {booking.endDate}</td>
                <td>{money(booking.rentalFee + booking.extensionFee)}</td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td className="actions">
                  {booking.status === "BOOKED" && <button disabled={pendingPickup !== null} onClick={() => handlePickup(booking.id)}>{pendingPickup === booking.id ? "Đang giao…" : "Giao xe"}</button>}
                  {booking.status === "ON_TRIP" && <button disabled={returning || extending} onClick={() => openDetail(booking.id)}>Trả xe</button>}
                  <button className="secondary" disabled={returning || extending} onClick={() => openDetail(booking.id)}>{["BOOKED", "ON_TRIP"].includes(booking.status) ? "Gia hạn / Lịch sử" : "Lịch sử"}</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        <div className="pager">
          <button disabled={pageInfo.page <= 1} onClick={() => goToPage(pageInfo.page - 1)}>Trang trước</button>
          <span>
            Trang {pageInfo.page} / {pageInfo.totalPages} · {pageInfo.totalItems} đơn
          </span>
          <button disabled={pageInfo.page >= pageInfo.totalPages} onClick={() => goToPage(pageInfo.page + 1)}>Trang sau</button>
        </div>
      </div>
      {detail && <section className="card" aria-label="Chi tiết đơn thuê">
        <div className="filter-row"><h3>Đơn #{detail.booking.id} · Chi tiết và lịch sử</h3><button className="secondary" disabled={returning || extending} onClick={() => setDetail(null)}>Đóng</button></div>
        <p>{detail.booking.car?.name} · {detail.booking.customerName} · {detail.booking.startDate} → {detail.booking.endDate}</p>
        <p>{STATUS_LABELS[detail.booking.status]} · Đã gia hạn {detail.booking.extensionCount}/3 lần · Tổng phí gia hạn: {money(detail.booking.extensionFee)}</p>
        {["BOOKED", "ON_TRIP"].includes(detail.booking.status) && <form className="filter-row" onSubmit={handleExtend}>
          <label>Số ngày thuê thêm <input aria-label="Số ngày thuê thêm" type="number" min="1" max="10" step="1" required value={extraDays} onChange={(e) => setExtraDays(e.target.value)} /></label>
          <button disabled={extending || returning} type="submit">{extending ? "Đang gia hạn…" : "Gia hạn"}</button>
        </form>}
        {detail.booking.status === "ON_TRIP" && <form className="filter-row" onSubmit={handleReturn}>
          <label>Số km đã chạy <input aria-label="Số km đã chạy" type="number" min="0" step="1" required value={returnForm.kmDriven} onChange={(e) => setReturnForm({ ...returnForm, kmDriven: e.target.value })} /></label>
          <label>Giờ trả xe <input aria-label="Giờ trả xe" type="time" required value={returnForm.returnTime} onChange={(e) => setReturnForm({ ...returnForm, returnTime: e.target.value })} /></label>
          <button type="submit" disabled={returning || extending}>{returning ? "Đang trả xe…" : "Xác nhận trả xe"}</button>
        </form>}
        {detail.booking.status === "ON_TRIP" && <p className="meta">Trả đúng ngày kết thúc sau 18:00 tính một ngày trễ (150% giá ngày). Trả ngày sau tính theo số ngày chênh lệch.</p>}
        {detail.booking.status === "RETURNED" && <div>
          <h4>Chi tiết thanh toán</h4>
          <p>Đã trả: {detail.booking.returnedDate} lúc {detail.booking.returnTime} · {detail.booking.kmDriven} km</p>
          <table aria-label="Chi tiết thanh toán"><tbody>
            <tr><th>Tiền thuê kỳ gốc</th><td>{money(detail.booking.rentalFee)}</td></tr>
            <tr><th>Phí gia hạn</th><td>{money(detail.booking.extensionFee)}</td></tr>
            <tr><th>Phí trả trễ</th><td>{money(detail.booking.lateFee)}</td></tr>
            <tr><th>Phí vượt km</th><td>{money(detail.booking.extraKmFee)}</td></tr>
            <tr><th>Tạm tính</th><td>{money(detail.booking.rentalFee + detail.booking.extensionFee + detail.booking.lateFee + detail.booking.extraKmFee)}</td></tr>
            <tr><th>Phí dịch vụ (4%, làm tròn xuống hàng nghìn)</th><td>{money(detail.booking.serviceFee)}</td></tr>
            <tr><th>Tổng thanh toán</th><td><strong>{money(detail.booking.totalAmount)}</strong></td></tr>
          </tbody></table>
        </div>}
        <p className="meta">Lịch sử gồm các lần được ghi nhận từ ứng dụng. Dữ liệu mẫu chỉ cung cấp tổng của các lần gia hạn trước đó.</p>
        <table>
          <thead><tr><th>Ngày gia hạn</th><th>Hạn cũ</th><th>Hạn mới</th><th>Thêm ngày</th><th>Phí lần này</th></tr></thead>
          <tbody>{detail.history.map((entry) => <tr key={entry.id}><td>{entry.createdAt}</td><td>{entry.oldEndDate}</td><td>{entry.newEndDate}</td><td>{entry.addedDays}</td><td>{money(entry.fee)}</td></tr>)}</tbody>
        </table>
        {detail.history.length === 0 && <p>Chưa có lần gia hạn được ghi nhận.</p>}
      </section>}
      <section className="card" aria-label="Báo cáo tháng">
        <h3>Báo cáo doanh thu tháng</h3>
        <form className="filter-row" onSubmit={handleReport}>
          <label>Tháng báo cáo <input aria-label="Tháng báo cáo" type="month" required value={reportMonth} onChange={(e) => { setReportMonth(e.target.value); setReport(null); }} /></label>
          <button type="submit" disabled={loadingReport}>{loadingReport ? "Đang tải…" : "Xem báo cáo"}</button>
        </form>
        <p className="meta">Chỉ tính đơn đã trả theo ngày trả thực tế trong tháng.</p>
        {report && <div>
          <p>Tháng {report.month}</p>
          <table aria-label="Doanh thu theo loại xe">
            <thead><tr><th>Loại xe</th><th>Số đơn đã trả</th><th>Doanh thu</th></tr></thead>
            <tbody>{report.byCarType.map((row) => <tr key={row.carType}><td>{row.carType}</td><td>{row.count}</td><td>{money(row.revenue)}</td></tr>)}</tbody>
            <tfoot><tr><th>Tổng cộng</th><td>{report.totalBookings}</td><td><strong>{money(report.totalRevenue)}</strong></td></tr></tfoot>
          </table>
        </div>}
      </section>
    </div>
  );
}
