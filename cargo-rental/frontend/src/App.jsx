import { useEffect, useState } from "react";
import { createBooking, fetchBookings, fetchCars, fetchHealth, pickUpCar, fetchBookingDetail, extendBooking } from "./api/bookingsApi";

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

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, listData] = await Promise.all([
        fetchHealth(),
        fetchBookings({ ...nextFilters, size: PAGE_SIZE }),
      ]);
      setToday(healthData.today);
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

  return (
    <div>
      <h1>CarGo</h1>
      <div className="meta">Quản lý thuê xe tự lái · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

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
                  <button className="secondary" onClick={() => openDetail(booking.id)}>{["BOOKED", "ON_TRIP"].includes(booking.status) ? "Gia hạn / Lịch sử" : "Lịch sử"}</button>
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
      {detail && <section className="card" aria-label="Chi tiết gia hạn">
        <div className="filter-row"><h3>Đơn #{detail.booking.id} · Gia hạn và lịch sử</h3><button className="secondary" onClick={() => setDetail(null)}>Đóng</button></div>
        <p>{detail.booking.car?.name} · {detail.booking.customerName} · {detail.booking.startDate} → {detail.booking.endDate}</p>
        <p>{STATUS_LABELS[detail.booking.status]} · Đã gia hạn {detail.booking.extensionCount}/3 lần · Tổng phí gia hạn: {money(detail.booking.extensionFee)}</p>
        {["BOOKED", "ON_TRIP"].includes(detail.booking.status) && <form className="filter-row" onSubmit={handleExtend}>
          <label>Số ngày thuê thêm <input aria-label="Số ngày thuê thêm" type="number" min="1" max="10" step="1" required value={extraDays} onChange={(e) => setExtraDays(e.target.value)} /></label>
          <button disabled={extending} type="submit">{extending ? "Đang gia hạn…" : "Gia hạn"}</button>
        </form>}
        <p className="meta">Lịch sử gồm các lần được ghi nhận từ ứng dụng. Dữ liệu mẫu chỉ cung cấp tổng của các lần gia hạn trước đó.</p>
        <table>
          <thead><tr><th>Ngày gia hạn</th><th>Hạn cũ</th><th>Hạn mới</th><th>Thêm ngày</th><th>Phí lần này</th></tr></thead>
          <tbody>{detail.history.map((entry) => <tr key={entry.id}><td>{entry.createdAt}</td><td>{entry.oldEndDate}</td><td>{entry.newEndDate}</td><td>{entry.addedDays}</td><td>{money(entry.fee)}</td></tr>)}</tbody>
        </table>
        {detail.history.length === 0 && <p>Chưa có lần gia hạn được ghi nhận.</p>}
      </section>}
    </div>
  );
}
