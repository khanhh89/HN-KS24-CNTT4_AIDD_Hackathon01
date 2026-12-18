# Đặc tả kỹ thuật (SPEC.md) — DeskHub Booking

## Quy ước chung
- Kỳ thuê tính cả `startDate` và `endDate`: `days = ChronoUnit.DAYS.between(startDate, endDate) + 1`.
- Chỉ đơn `RESERVED` và `ACTIVE` giữ chỗ; `CANCELLED` và `COMPLETED` không giữ chỗ.
- Ngày của khu hết chỗ khi số đơn giữ chỗ chứa ngày đó `== zone.seatCount`.
- Cùng khách = cùng `customerName` (khớp chính xác).
- `TODAY` đọc từ `DESKHUB_TODAY`.

---

## 4.1 Tìm kiếm, lọc loại khu & Check-in

### Tìm kiếm (`q`) & Lọc (`status`, `zoneType`) trên `GET /api/bookings`
- **Quy tắc**:
  - `q`: bỏ dấu cách hai đầu (`trim()`), so khớp không phân biệt hoa thường với `customerName`. Nếu `q` rỗng hoặc toàn dấu cách → không lọc theo `q`.
  - `zoneType`: phải thuộc `{OPEN, QUIET, PRIVATE}` (nếu truyền). Giá trị khác → `400 { "error": "..." }`.
  - `q`, `status`, `zoneType` có thể kết hợp đồng thời (AND).
- **Trường hợp biên**: `q="   "` trả về toàn bộ danh sách (theo `status`/`zoneType` nếu có).
- **Phạm vi KHÔNG làm**: Không tìm kiếm mờ (fuzzy), không tìm theo số điện thoại/email.

### Check-in (`POST /api/bookings/{id}/check-in`)
- **Quy tắc**:
  - Không tìm thấy đơn → `404`.
  - Đơn không ở trạng thái `RESERVED` → `409`.
  - `TODAY` nằm ngoài `[startDate, endDate]` (tính cả hai đầu) → `409`.
  - Hợp lệ → chuyển `status = ACTIVE`, trả về `200` cùng thông tin đơn sau cập nhật.
- **Trường hợp biên**: `TODAY == startDate` hoặc `TODAY == endDate` đều check-in được.
- **Phạm vi KHÔNG làm**: Không tự động thu thêm phí khi check-in.

---

## 4.2 Gia hạn đơn (`POST /api/bookings/{id}/extend`)

### Quy tắc
- **Validate đầu vào (`400`)**: `extraDays` bắt buộc là số nguyên trong đoạn `1..10`. Thiếu, chuỗi (`"abc"`), số thập phân (`3.5`), `< 1`, `> 10` → `400`.
- **Thứ tự kiểm tra**: `400` (input) → `404` (không thấy đơn) → `409` (vi phạm nghiệp vụ).
- **Điều kiện `409`**:
  1. Đơn không phải `RESERVED` hoặc `ACTIVE`.
  2. `endDate < TODAY` (`endDate == TODAY` vẫn gia hạn được).
  3. Đã gia hạn 3 lần (`extensionCount >= 3`).
  4. Vượt hạn mức khách 20 ngày: tổng số ngày của mọi đơn `RESERVED`/`ACTIVE` cùng `customerName` (đơn đang gia hạn tính theo `newEndDate = endDate + extraDays`) `> 20` → `409` (`= 20` được). `CANCELLED`/`COMPLETED` không cộng.
  5. Khu hết chỗ trong các ngày được thêm (xem Quy tắc tự quyết bên dưới).
- **Giới hạn 14 ngày**: KHÔNG áp dụng khi gia hạn.
- **Tính phí**:
  - `fee = min(extraDays, 5) * dailyPrice + max(extraDays - 5, 0) * Math.round(dailyPrice * 0.7)`
  - Không thay đổi giá ngày của khu.
- **Cập nhật & Lưu trữ (trong 1 transaction, khoá dòng đơn)**:
  - Cập nhật `endDate = newEndDate`, `extensionCount += 1`, `extensionFee += fee`.
  - Ghi 1 dòng vào bảng `booking_extensions` (MySQL): `booking_id`, `previous_end_date`, `new_end_date`, `extra_days`, `fee`, `extended_date = TODAY`.
  - Trả về `200`: thông tin đơn sau gia hạn + `fee` (của lần này) + `history` (danh sách mọi lần gia hạn đọc từ MySQL, sắp xếp cũ → mới).
- **Phạm vi KHÔNG làm**: Không cho gia hạn đơn `CANCELLED`/`COMPLETED`, không cho giảm ngày thuê.

### QUY TẮC TỰ QUYẾT – Gia hạn khi khu hết chỗ
- **Câu hỏi**: Nếu một ngày được thêm (`endDate + 1 .. newEndDate`) đã bị các đơn `RESERVED`/`ACTIVE` khác giữ kín chỗ của khu thì xử lý sao?
- **Quyết định**: **TỪ CHỐI** với mã `409` và thông báo rõ. Không gia hạn một phần, không thu phí, không ghi lịch sử, không đổi gì. Chỉ kiểm tra các ngày được thêm (`endDate + 1 .. newEndDate`) và không đếm chính đơn đang gia hạn.
- **Lý do**: Chỗ đó đã hứa cho khách khác; từ chối tránh overbooking, tránh phải hoàn/tính phí một phần, giúp lễ tân dễ đoán hành vi hệ thống.
- **Ca kiểm**: Đơn `#3` (Private Booth 1, `seatCount = 1`, hết kỳ `2026-12-16`) thêm 2 ngày → ngày `2026-12-18` đã có `#4` giữ chỗ → `409`; thêm 1 ngày (đến `2026-12-17`) → được (`200`).

---

## 4.3 Trả chỗ & Báo cáo tháng

### Trả chỗ (`POST /api/bookings/{id}/check-out`)
- **Quy tắc**:
  - `cardReturned` bắt buộc là boolean `true`/`false` (thiếu hoặc `"abc"` → `400`).
  - Không tìm thấy đơn → `404`.
  - Đơn không phải `ACTIVE` → `409`.
  - `overstayDays = max(0, TODAY - endDate)` (trả sớm = `0`, không hoàn tiền ngày chưa ngồi).
  - `overstayFee = dailyPrice * min(overstayDays, 3)`.
  - `cardFee = cardReturned ? 0 : 200000`.
  - `totalDeduction = overstayFee + cardFee`.
  - Nếu `deposit >= totalDeduction`: `refundAmount = deposit - totalDeduction`, `extraCharge = 0`.
  - Nếu `deposit < totalDeduction`: `extraCharge = totalDeduction - deposit`, `refundAmount = 0`.
  - Lưu 4 số tiền (`overstayFee`, `cardFee`, `refundAmount`, `extraCharge`), `status = COMPLETED`, `checkoutDate = TODAY` trong transaction + khoá dòng đơn. Trả về `200` đơn sau cập nhật.
  - Đơn `COMPLETED` không check-in/gia hạn được (`409`).
- **Phạm vi KHÔNG làm**: Không hoàn tiền khi trả sớm.

### Báo cáo tháng (`GET /api/reports/monthly?month=YYYY-MM`)
- **Quy tắc**:
  - `month` bắt buộc đúng định dạng `YYYY-MM` và là tháng hợp lệ (thiếu, `2026-13`, `abc`, `2026-1` → `400`).
  - Chỉ tính đơn `COMPLETED` có `checkoutDate` thuộc tháng đó (không xét `startDate`/`endDate`).
  - Doanh thu mỗi đơn = `bookingFee + extensionFee + overstayFee + cardFee`.
  - Luôn trả đủ 3 nhóm `OPEN`, `QUIET`, `PRIVATE` (không có đơn thì `0` đơn, `0` doanh thu), kèm tổng số đơn và tổng doanh thu.
- **Phạm vi KHÔNG làm**: Không tính đơn `RESERVED`, `ACTIVE`, `CANCELLED`.
