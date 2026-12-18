# AGENTS.md — Quy ước dự án DeskHub Booking

## 1. Tech Stack & Lệnh chạy / Build
- **Backend**: Java 17, Spring Boot 3, Gradle, MySQL 8 (cổng `8080`).
  - Build/test: `cd deskhub-booking/backend && ./gradlew build` (Windows: `.\gradlew.bat build`)
  - Run: `cd deskhub-booking/backend && ./gradlew bootRun` (Windows: `.\gradlew.bat bootRun`)
- **Frontend**: React + Vite (cổng `5173`).
  - Install: `cd deskhub-booking/frontend && npm install`
  - Build: `cd deskhub-booking/frontend && npm run build`
  - Dev: `cd deskhub-booking/frontend && npm run dev`
- **Database**: MySQL 8, khởi tạo lại dữ liệu bằng `deskhub-booking/database/init.sql` (luôn dừng Backend trước khi chạy `init.sql`, sau đó bật lại Backend).

## 2. Kiến trúc & Phân tầng
- Phân tầng rõ ràng: `controller` -> `service` -> `repository` -> `model` / `dto`.
- Mọi luật nghiệp vụ (tính phí, kiểm tra trạng thái, hạn mức, kiểm tra hết chỗ, quyết toán) nằm ở `service`, không đặt trong `controller` hoặc `repository`.
- Tên tệp, lớp, biến, hàm, bảng, cột mới: **tiếng Anh có nghĩa**.

## 3. Quy ước dữ liệu & API
- **Tiền tệ**: Số nguyên VND (`long` / `BIGINT` / `int`), làm tròn bằng `Math.round(...)` khi nhân tỷ lệ.
- **Ngày tháng**: Kỳ thuê tính cả `startDate` và `endDate` (`days = endDate - startDate + 1`). `TODAY` đọc từ biến môi trường `DESKHUB_TODAY` (mặc định `2026-12-15` trong `.env`).
- **Định dạng lỗi**: `{ "error": "..." }` với HTTP status:
  - `400`: dữ liệu đầu vào sai/thiếu/sai định dạng.
  - `404`: không tìm thấy tài nguyên (booking/zone).
  - `409`: vi phạm trạng thái hoặc quy tắc nghiệp vụ.

## 4. Ràng buộc cứng (CẤM)
- **CẤM** viết cứng `id`, ngày, số tiền, tên/giá khu trong mã nguồn (đề chấm trên bộ dữ liệu khác cùng cấu trúc bảng).
- **CẤM** sửa `sample-agent.diff`, `deskhub-booking/database/init.sql`, giá trị `DESKHUB_TODAY` trong `.env`.
- **CẤM** commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`.
- Bảng lịch sử gia hạn (`booking_extensions`) phải được tạo lúc Backend khởi động bằng `CREATE TABLE IF NOT EXISTS` (vì `init.sql` xoá và tạo lại CSDL).
- Thao tác gia hạn và trả chỗ phải chạy trong một `@Transactional` và khoá dòng đơn (`PESSIMISTIC_WRITE` / `FOR UPDATE`).

## 5. Định nghĩa "Xong" (Definition of Done)
Một bước chỉ được coi là xong khi:
1. Build pass (`gradlew build` / `npm run build`).
2. Kiểm tra bằng `curl` thật khớp đặc tả (hoặc kiểm tra giao diện không lỗi console đỏ).
3. `git diff --stat` đúng phạm vi, không chứa tệp cấm.
4. Đã `git commit` và `git push`.
