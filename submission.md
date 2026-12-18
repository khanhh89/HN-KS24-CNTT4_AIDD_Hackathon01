# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:*Đào Xuân Khánh*
- **Lớp:*CNTT4*
- **Link repository GitHub:** https://github.com/khanhh89/HN-KS24-CNTT4_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.12 LTS, Node.js v24.21.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
- AGENTS.md: quy ước dự án, stack, lệnh build/run, phân tầng controller/service/repository/dto, quy tắc tiền tệ/ngày tháng/lỗi 400-404-409 và các ràng buộc cứng.
- docs/SPEC.md: đặc tả chi tiết 4.1, 4.2, 4.3, trường hợp biên và phạm vi không làm. Quyết định tự quyết về gia hạn khi khu hết chỗ nằm tại mục "4.2 Gia hạn đơn -> QUY TẮC TỰ QUYẾT – gia hạn khi khu hết chỗ".
- docs/PLAN.md: kế hoạch triển khai từng bước (Bước 2 -> Bước 10) kèm cách kiểm chứng.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

```shell
GET http://localhost:8080/api/bookings?q=bui
GET http://localhost:8080/api/bookings?q=%20Ly
GET http://localhost:8080/api/bookings?zoneType=XXX
POST http://localhost:8080/api/bookings/1/check-in
POST http://localhost:8080/api/bookings/4/check-in
POST http://localhost:8080/api/bookings/999/check-in
```

```text
[4.1-q-bui] HTTP 200: {"bookings":[{"id":8,...,"customerName":"Bui Thanh Mai","status":"ACTIVE",...},{"id":22,...,"customerName":"Bui Thanh Mai","status":"COMPLETED",...}]}
[4.1-q-space-Ly] HTTP 200: {"bookings":[{"id":11,...,"customerName":"Ly Hoang Yen","status":"RESERVED",...},{"id":12,...,"customerName":"Ly Hoang Yen","status":"CANCELLED",...}]}
[4.1-zoneType-XXX] HTTP 400: {"error":"Invalid zoneType filter"}
[4.1-checkin-1] HTTP 200: {"booking":{"id":1,...,"customerName":"Nguyen Minh Anh","status":"ACTIVE",...}}
[4.1-checkin-4] HTTP 409: {"error":"Check-in is only allowed within the booking period"}
[4.1-checkin-999] HTTP 404: {"error":"Booking not found"}
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
POST http://localhost:8080/api/bookings/10/extend  body={"extraDays":8}
POST http://localhost:8080/api/bookings/1/extend   body={"extraDays":5}
POST http://localhost:8080/api/bookings/1/extend   body={"extraDays":6}
POST http://localhost:8080/api/bookings/11/extend  body={"extraDays":8}
POST http://localhost:8080/api/bookings/1/extend   body={"extraDays":3.5}
POST http://localhost:8080/api/bookings/5/extend   body={"extraDays":1}
POST http://localhost:8080/api/bookings/8/extend   body={"extraDays":1} (lần 4)
GET  http://localhost:8080/api/bookings/8/extensions (sau khi restart Backend)
```

```text
[4.2-10-plus8] HTTP 200: {"fee":710000,"booking":{"id":10,"endDate":"2026-12-28","extensionCount":1,"extensionFee":710000,...},"history":[{"id":1,"bookingId":10,"previousEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedDate":"2026-12-15"}]}
[4.2-1-plus5] HTTP 200: {"fee":600000,"booking":{"id":1,"endDate":"2026-12-24","extensionCount":1,"extensionFee":600000,...}}
[4.2-1-plus6] HTTP 409: {"error":"Customer total active/reserved days cannot exceed 20"}
[4.2-11-plus8] HTTP 200: {"booking":{"id":11,"endDate":"2026-12-27","extensionCount":1,"extensionFee":1278000,...},"fee":1278000}
[4.2-3.5] HTTP 400: {"error":"extraDays must be an integer between 1 and 10"}
[4.2-5-expired] HTTP 409: {"error":"Cannot extend an expired booking"}
[4.2-8-ext4] HTTP 409: {"error":"Maximum 3 extensions reached"}
[4.2-history-8] HTTP 200: {"history":[{"id":2,"bookingId":8,"previousEndDate":"2026-12-15","newEndDate":"2026-12-16","extraDays":1,"fee":150000,"extendedDate":"2026-12-15"},{"id":3,...},{"id":4,...}]}
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
POST http://localhost:8080/api/bookings/5/check-out  body={"cardReturned":true}
POST http://localhost:8080/api/bookings/6/check-out  body={"cardReturned":false}
POST http://localhost:8080/api/bookings/7/check-out  body={}
POST http://localhost:8080/api/bookings/1/check-out  body={"cardReturned":true}
POST http://localhost:8080/api/bookings/3/extend     body={"extraDays":2}
GET  http://localhost:8080/api/reports/monthly?month=2026-11
GET  http://localhost:8080/api/reports/monthly?month=2026-13
```

```text
[4.3-5-true] HTTP 200: {"booking":{"id":5,"status":"COMPLETED","overstayFee":100000,"cardFee":0,"refundAmount":100000,"extraCharge":0,"checkoutDate":"2026-12-15",...}}
[4.3-6-false] HTTP 200: {"booking":{"id":6,"status":"COMPLETED","overstayFee":540000,"cardFee":200000,"refundAmount":0,"extraCharge":240000,"checkoutDate":"2026-12-15",...}}
[4.3-missing] HTTP 400: {"error":"cardReturned must be a boolean"}
[4.3-1-reserved] HTTP 409: {"error":"Only ACTIVE bookings can check out"}
[4.2-3-plus2-full] HTTP 409: {"error":"Zone is full on 2026-12-18"}
[4.3-report-2026-11] HTTP 200: {"totalBookings":4,"zones":[{"zoneType":"OPEN","bookingCount":2,"revenue":1340000},{"zoneType":"QUIET","bookingCount":1,"revenue":750000},{"zoneType":"PRIVATE","bookingCount":1,"revenue":2100000}],"month":"2026-11","totalRevenue":4190000}
[4.3-report-2026-13] HTTP 400: {"error":"Invalid month value"}
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.java` dòng 216 (diff dòng 216): `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` | Làm thay đổi giá ngày của thực thể `Zone` trong `@Transactional`, khiến Hibernate ghi đè giá ngày của khu xuống DB. VD: khu của `#10` là `Open Hall B` (id 2, giá `100000`); sau khi gia hạn `#10` thêm 8 ngày, giá ngày khu 2 bị ghi đè từ `100000` xuống `70000`. | Không gọi `zone.setDailyRate(...)`; tính `long discountedRate = Math.round(zone.getDailyRate() * 0.7);` vào biến cục bộ. |
| 2 | `BookingService.java` dòng 297–300 (diff dòng 297–300): `findByCustomerNameAndStatusNot(booking.getCustomerName(), BookingStatus.COMPLETED)` | Chỉ loại trừ `COMPLETED` nên đếm cả đơn `CANCELLED` vào hạn mức 20 ngày. VD: khách `Ly Hoang Yen` có `#11` (4 ngày, `RESERVED`) và `#12` (12 ngày, `CANCELLED`). Khi `#11` thêm 8 ngày: đúng là `4 + 8 = 12` -> được; mã lỗi cộng thêm 12 ngày đơn huỷ nên `12 + 12 = 24 > 20` -> `409` sai. | Dùng `findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES)` để chỉ tính `RESERVED` và `ACTIVE`. |
| 3 | `BookingService.java` dòng 297–300 & 321 (diff dòng 297–300 & 321): `heldDaysOfOtherBookings(booking)` không lọc bỏ chính `booking` đang gia hạn, rồi dòng 321 cộng thêm `lengthOf(booking.getStartDate(), newEndDate)` | Đếm trùng số ngày cũ của chính đơn đang gia hạn. VD: `Nguyen Minh Anh` có `#1` (5 ngày) và `#7` (10 ngày). Khi `#1` thêm 5 ngày: đúng là `10 + 10 = 20` -> được; mã lỗi cộng cả `#1` cũ (5) + `#7` (10) + độ dài mới (10) = `25 > 20` -> `409` sai. | Lọc bỏ `!other.getId().equals(booking.getId())` trong `heldDaysOfOtherBookings(booking)`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
git log --oneline:
2ac8853 docs: fill submission evidence
6b4376b feat: checkout and monthly report UI
7b14c7b feat: checkout, deposit settlement and monthly report (backend)
ffd2a5a feat: extension button and history view (frontend)
7ab7c8d feat: booking extension with fee, quota and history (backend)
7382537 feat: zone type filter and check-in button (frontend)
78d5b90 feat: search fix, zone type filter and check-in (backend)
2e88325 docs: add project conventions, spec and plan
859bbb2 chore: initial starter-kit (unmodified)

git diff --stat 859bbb2..HEAD:
 AGENTS.md                                          |  38 ++++
 .../config/BookingExtensionSchemaInitializer.java  |  31 +++
 .../com/deskhub/controller/BookingController.java  |  31 ++-
 .../com/deskhub/controller/ReportController.java   |  23 +++
 .../main/java/com/deskhub/dto/CheckOutRequest.java |  15 ++
 .../java/com/deskhub/dto/ExtendBookingRequest.java |  15 ++
 .../java/com/deskhub/model/BookingExtension.java   |  82 ++++++++
 .../repository/BookingExtensionRepository.java     |   9 +
 .../com/deskhub/repository/BookingRepository.java  |  11 +
 .../java/com/deskhub/service/BookingService.java   | 212 ++++++++++++++++++-
 deskhub-booking/frontend/src/App.jsx               | 224 ++++++++++++++++++++-
 deskhub-booking/frontend/src/api/bookingsApi.js    |  41 +++-
 docs/PLAN.md                                       |  17 ++
 docs/SPEC.md                                       |  85 ++++++++
 submission.md                                      |  67 ++++--
 15 files changed, 878 insertions(+), 23 deletions(-)

git status: nothing to commit, working tree clean (sau commit).
npm run build (deskhub-booking/frontend): vite v5.4.21 built in 861ms (0 errors).
Nhận xét: Toàn bộ thay đổi nằm đúng phạm vi tài liệu, backend và frontend của bài toán; không sửa sample-agent.diff, database/init.sql hay DESKHUB_TODAY trong .env.
```
