# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:**
- **Lớp:**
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
# Ghi chú: Môi trường làm việc không cài đặt MySQL 8 nên không thể chạy bootRun và curl trực tiếp.
# Đã kiểm chứng biên dịch và build thành công bằng:
cd deskhub-booking/backend && .\gradlew.bat build
cd deskhub-booking/frontend && npm run build
```

```text
Backend: BUILD SUCCESSFUL (Gradle 8.10.2)
Frontend: vite v5.4.21 built in 861ms (0 errors)
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
# Ghi chú: Môi trường làm việc không cài đặt MySQL 8 nên chưa chạy curl trực tiếp.
# Logic gia hạn, khoá dòng PESSIMISTIC_WRITE, validate extraDays (JsonNode isIntegralNumber), hạn mức 20 ngày, phí 100%/70% và bảng booking_extensions (IF NOT EXISTS) đã được cài đặt và build pass.
```

```text
Backend: BUILD SUCCESSFUL
Frontend: vite build pass
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
# Ghi chú: Môi trường làm việc không cài đặt MySQL 8 nên chưa chạy curl trực tiếp.
# Logic check-out (validate boolean chặt, overstayFee trần 3 ngày, cardFee 200000, refundAmount/extraCharge) và GET /api/reports/monthly đã được cài đặt và build pass.
```

```text
Backend: BUILD SUCCESSFUL
Frontend: vite build pass
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.java` dòng 216 (diff dòng 216): `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` | Làm thay đổi giá ngày của thực thể `Zone` trong `@Transactional`, khiến Hibernate ghi đè giá ngày của khu xuống DB (giảm còn 70% vĩnh viễn). VD: gia hạn đơn `#10` (+8 ngày, Open Desk giá `100000`) làm `dailyRate` của Open Desk bị đổi thành `70000`. | Không gọi `zone.setDailyRate(...)`; tính `long discountedRate = Math.round(zone.getDailyRate() * 0.7);` vào biến cục bộ. |
| 2 | `BookingService.java` dòng 297–300 (diff dòng 297–300): `findByCustomerNameAndStatusNot(booking.getCustomerName(), BookingStatus.COMPLETED)` | Chỉ loại trừ `COMPLETED` nên đếm cả đơn `CANCELLED` vào hạn mức 20 ngày. VD: khách `"Ly"` có đơn `#11` (`ACTIVE`, 8 ngày) và `#12` (`CANCELLED`, 8 ngày); khi gia hạn `#11` thêm 8 ngày bị tính `8+8+8=24 > 20` và từ chối `409`, dù thực tế chỉ `16 <= 20`. | Dùng `findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES)` để chỉ tính `RESERVED` và `ACTIVE`. |
| 3 | `BookingService.java` dòng 297–300 & 321 (diff dòng 297–300 & 321): `heldDaysOfOtherBookings(booking)` không lọc bỏ chính `booking` đang gia hạn, rồi dòng 321 cộng thêm `lengthOf(booking.getStartDate(), newEndDate)` | Đếm trùng số ngày cũ của chính đơn đang gia hạn. VD: đơn `#1` (`RESERVED`, 10 ngày) gia hạn thêm 5 ngày (tổng đúng 15 ngày `<= 20`) bị tính thành `10 + 15 = 25 > 20` và bị từ chối `409`. | Lọc bỏ `!other.getId().equals(booking.getId())` trong `heldDaysOfOtherBookings(booking)`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
git log --oneline:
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
 14 files changed, 825 insertions(+), 9 deletions(-)

git status: clean (không có thay đổi chưa commit).
npm run build (deskhub-booking/frontend): pass (vite v5.4.21 built in 861ms).
Nhận xét: Toàn bộ thay đổi nằm đúng phạm vi tài liệu, backend và frontend của bài toán; không sửa sample-agent.diff, database/init.sql hay .env.
```
