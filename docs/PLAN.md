# Kế hoạch triển khai (PLAN.md)

- **Bước 2 – 4.1 Backend + MySQL**: Sửa `GET /api/bookings` (`q` trim + case-insensitive, `zoneType` filter + 400) và thêm `POST /api/bookings/{id}/check-in`.
  - *Kiểm*: Nạp lại `init.sql`, chạy `curl` kiểm tra `q=bui`, `q=" Ly"`, `q="   "`, `q=bui&status=ACTIVE`, `zoneType=QUIET&status=ACTIVE`, `zoneType=XXX` (400), check-in `#1` (200), `#4` (409), `#21` (409), `#999` (404), `#1` lần nữa (409).
- **Bước 3 – 4.1 Frontend**: Thêm ô chọn `zoneType` (kết hợp `status` + `q`), nút Check-in trên đơn `RESERVED`, hiển thị lỗi API, reload sau thành công.
  - *Kiểm*: `npm run build` pass, kiểm tra trên trình duyệt không lỗi console đỏ.
- **Bước 4 – 4.2 Backend + MySQL**: Tạo bảng `booking_extensions` lúc khởi động (`IF NOT EXISTS`), thêm `POST /api/bookings/{id}/extend` (transaction + khoá dòng, validate `extraDays` chặt, hạn mức 20 ngày, tối đa 3 lần, kiểm tra hết chỗ, tính phí 100%/70%, lưu lịch sử).
  - *Kiểm*: Nạp lại `init.sql` giữa các nhóm test `curl`: `#10 +8` (fee 710000), `#1 +5` (200), `#1 +6` (409), `#11 +8` (200), `extraDays` sai (400), `#5` (409), `#8` (200), `#13` (409), `#999` (404), lần 4 (409), `#3 +2` (409), `#3 +1` (200), restart Backend lịch sử vẫn còn.
- **Bước 5 – 4.2 Frontend**: Thêm nút Gia hạn (nhập `extraDays`) và khu vực xem lịch sử gia hạn từng đơn (đọc từ API).
  - *Kiểm*: `npm run build` pass, tải lại trang lịch sử vẫn còn.
- **Bước 6 – 4.3 Trả chỗ Backend**: Thêm `POST /api/bookings/{id}/check-out` (validate `cardReturned` boolean chặt, tính `overstayFee`, `cardFee`, `refundAmount`, `extraCharge`, lưu `COMPLETED` + `checkoutDate`).
  - *Kiểm*: Nạp lại `init.sql`, `curl` `#5` true, `#6` false, `#8` true/false, input sai (400), `#1` (409), `#999` (404), sau COMPLETED check-in/gia hạn (409).
- **Bước 7 – Báo cáo tháng Backend**: Thêm `GET /api/reports/monthly?month=YYYY-MM`.
  - *Kiểm*: `curl` `2026-11` (OPEN 2/1340000, QUIET 1/750000, PRIVATE 1/2100000, tổng 4/4190000), `month` sai (400), tháng trống (toàn 0).
- **Bước 8 – Giao diện 4.3 & Báo cáo + Kiểm hồi quy**: Nút Trả chỗ trên `ACTIVE` (chọn `cardReturned`, hiện 4 số tiền), màn Báo cáo tháng (chọn tháng, bảng 3 nhóm + tổng). Kiểm hồi quy tạo đơn, 409 hết chỗ, lọc status, `npm run build`, `gradlew build`.
- **Bước 9 – 4.4 Phản biện `sample-agent.diff`**: Đọc `sample-agent.diff`, đối chiếu `docs/SPEC.md`, chỉ ra đúng 3 lỗi nghiệp vụ + hậu quả + ví dụ + cách sửa.
- **Bước 10 – `submission.md` + Kiểm cuối**: Điền `submission.md` từ dữ liệu thật, kiểm `npm run build`, `git status`, `git log --oneline`, tệp cấm, commit và push.
