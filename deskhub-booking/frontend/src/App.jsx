import { useEffect, useState } from "react";
import {
  checkInBooking,
  checkOutBooking,
  createBooking,
  extendBooking,
  fetchBookings,
  fetchExtensionHistory,
  fetchHealth,
  fetchMonthlyReport,
  fetchZones,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  zoneId: "1",
  customerName: "",
  startDate: "2026-12-20",
  endDate: "2026-12-21",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  ACTIVE: "Đang ngồi",
  COMPLETED: "Đã trả chỗ",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", q: "", zoneType: "" });
  const [banner, setBanner] = useState(null);
  const [extendTargetId, setExtendTargetId] = useState(null);
  const [extraDaysInput, setExtraDaysInput] = useState("1");
  const [historyModal, setHistoryModal] = useState(null);
  const [checkoutTargetId, setCheckoutTargetId] = useState(null);
  const [cardReturnedInput, setCardReturnedInput] = useState(true);
  const [checkoutResult, setCheckoutResult] = useState(null);
  const [reportMonth, setReportMonth] = useState("2026-11");
  const [reportData, setReportData] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchZones()
      .then((data) => setZones(data.zones))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleCheckIn(id) {
    try {
      await checkInBooking(id);
      setBanner({ type: "ok", text: `Đã check-in đơn #${id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleExtendSubmit(id) {
    try {
      const data = await extendBooking(id, Number(extraDaysInput));
      setBanner({ type: "ok", text: `Đã gia hạn đơn #${id} (phí ${money(data.fee)})` });
      setExtendTargetId(null);
      setHistoryModal({ bookingId: id, history: data.history || [] });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleShowHistory(id) {
    try {
      const data = await fetchExtensionHistory(id);
      setHistoryModal({ bookingId: id, history: data.history || [] });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckOutSubmit(id) {
    try {
      const data = await checkOutBooking(id, cardReturnedInput);
      setCheckoutResult(data.booking);
      setCheckoutTargetId(null);
      setBanner({ type: "ok", text: `Đã trả chỗ đơn #${id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleLoadReport(e) {
    e.preventDefault();
    try {
      const data = await fetchMonthlyReport(reportMonth);
      setReportData(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.zoneId} onChange={(e) => setForm({ ...form, zoneId: e.target.value })}>
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({money(zone.dailyRate)}/ngày, {zone.seatCount} chỗ)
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
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.zoneType} onChange={(e) => changeFilter("zoneType", e.target.value)}>
            <option value="">Tất cả loại khu</option>
            <option value="OPEN">OPEN</option>
            <option value="QUIET">QUIET</option>
            <option value="PRIVATE">PRIVATE</option>
          </select>
          <input placeholder="Tìm tên khách" value={filters.q} onChange={(e) => changeFilter("q", e.target.value)} />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Khu</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê</th><th>Cọc</th><th>Trạng thái</th><th>Hành động</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.zone?.name}</td>
                <td>{booking.customerName}</td>
                <td>{booking.startDate} → {booking.endDate}</td>
                <td>{money(booking.bookingFee + booking.extensionFee)}</td>
                <td>{money(booking.deposit)}</td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td>
                  {booking.status === "RESERVED" && (
                    <button type="button" onClick={() => handleCheckIn(booking.id)}>
                      Check-in
                    </button>
                  )}
                  {(booking.status === "RESERVED" || booking.status === "ACTIVE") && (
                    <>
                      <button
                        type="button"
                        onClick={() => {
                          setExtendTargetId(booking.id);
                          setExtraDaysInput("1");
                        }}
                      >
                        Gia hạn
                      </button>
                      {extendTargetId === booking.id && (
                        <span>
                          <input
                            type="number"
                            min="1"
                            max="10"
                            value={extraDaysInput}
                            onChange={(e) => setExtraDaysInput(e.target.value)}
                            style={{ width: "60px", marginLeft: "4px" }}
                          />
                          <button type="button" onClick={() => handleExtendSubmit(booking.id)}>
                            Xác nhận
                          </button>
                        </span>
                      )}
                    </>
                  )}
                  <button type="button" onClick={() => handleShowHistory(booking.id)}>
                    Lịch sử
                  </button>
                  {booking.status === "ACTIVE" && (
                    <>
                      <button
                        type="button"
                        onClick={() => {
                          setCheckoutTargetId(booking.id);
                          setCardReturnedInput(true);
                        }}
                      >
                        Trả chỗ
                      </button>
                      {checkoutTargetId === booking.id && (
                        <span>
                          <select
                            value={String(cardReturnedInput)}
                            onChange={(e) => setCardReturnedInput(e.target.value === "true")}
                            style={{ marginLeft: "4px" }}
                          >
                            <option value="true">Đã trả thẻ</option>
                            <option value="false">Mất thẻ</option>
                          </select>
                          <button type="button" onClick={() => handleCheckOutSubmit(booking.id)}>
                            Xác nhận trả
                          </button>
                        </span>
                      )}
                    </>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {historyModal && (
        <div className="card">
          <h3>Lịch sử gia hạn đơn #{historyModal.bookingId}</h3>
          {historyModal.history.length === 0 ? (
            <p>Chưa có lịch sử gia hạn.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Ngày gia hạn</th><th>Kỳ cũ</th><th>Kỳ mới</th><th>Số ngày</th><th>Phí</th>
                </tr>
              </thead>
              <tbody>
                {historyModal.history.map((item) => (
                  <tr key={item.id}>
                    <td>{item.extendedDate}</td>
                    <td>{item.previousEndDate}</td>
                    <td>{item.newEndDate}</td>
                    <td>+{item.extraDays}</td>
                    <td>{money(item.fee)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <button type="button" onClick={() => setHistoryModal(null)}>Đóng</button>
        </div>
      )}

      {checkoutResult && (
        <div className="card">
          <h3>Quyết toán trả chỗ đơn #{checkoutResult.id}</h3>
          <p>Phí quá hạn: {money(checkoutResult.overstayFee)}</p>
          <p>Phí mất thẻ: {money(checkoutResult.cardFee)}</p>
          <p>Hoàn cọc: {money(checkoutResult.refundAmount)}</p>
          <p>Thu thêm: {money(checkoutResult.extraCharge)}</p>
          <button type="button" onClick={() => setCheckoutResult(null)}>Đóng</button>
        </div>
      )}

      <div className="card">
        <h3>Báo cáo doanh thu tháng</h3>
        <form className="filter-row" onSubmit={handleLoadReport}>
          <input
            type="month"
            value={reportMonth}
            onChange={(e) => setReportMonth(e.target.value)}
          />
          <button type="submit">Xem báo cáo</button>
        </form>
        {reportData && (
          <table>
            <thead>
              <tr>
                <th>Loại khu</th><th>Số đơn</th><th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {reportData.zones.map((z) => (
                <tr key={z.zoneType}>
                  <td>{z.zoneType}</td>
                  <td>{z.bookingCount}</td>
                  <td>{money(z.revenue)}</td>
                </tr>
              ))}
              <tr>
                <td><strong>Tổng</strong></td>
                <td><strong>{reportData.totalBookings}</strong></td>
                <td><strong>{money(reportData.totalRevenue)}</strong></td>
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
