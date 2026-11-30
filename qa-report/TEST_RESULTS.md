# KẾT QUẢ KIỂM THỬ E2E (TEST RESULTS — CẬP NHẬT SAU FIX)

- **Ngày kiểm thử**: 2026-11-30
- **Môi trường**: `http://localhost:8080` (Spring Boot `dev` profile, H2 in-memory DB với `NON_KEYWORDS=MONTH,YEAR;MODE=MySQL`)
- **Công cụ**: Chrome Browser Agent (E2E UI + Console + Network)

## Tổng hợp kết quả

| Trạng thái | Số lượng |
| :--- | :---: |
| **PASS** | 27 |
| **FAIL** | 5 |
| **INCOMPLETE / PARTIAL** | 2 |
| **BLOCKED** | 0 |
| **Tổng số đã kiểm thử** | **34** |

---

## Chi tiết các Test Case đã Re-test & Kiểm thử mới

| Test ID | Role | Module | Kết quả mong đợi | Kết quả thực tế | Trạng thái |
| :--- | :--- | :--- | :--- | :--- | :---: |
| `TC-STAB-01` | Guest | Stability | `/non-existent-page` trả về trang 404 | Trả về HTTP `404` HTML (`404 - Không tìm thấy trang`) | **PASS** |
| `TC-AUTH-03` | Guest | Auth | Đăng nhập sai hiện thông báo lỗi | Hiển thị inline `Sai tài khoản hoặc mật khẩu` không reload trang | **PASS** |
| `TC-ADM-01` | Admin | Users | Tìm `"teacher1"` ra kết quả | Trả về đúng 1 dòng `teacher1` (`Nguyễn Văn An`) | **PASS** |
| `TC-ADM-06` | Admin | Attendance | `/admin/attendance?sessionId=1` tải bảng điểm danh | Đã tải được thông tin buổi học (`Toán 9A`, `2026-09-02`), nhưng bảng vẫn báo `Lỗi tải điểm danh.` | **FAIL** |
| `TC-STU-01` | Student | Dashboard | `/student/dashboard` hiển thị không lỗi JS | Redirect đúng, `0` lỗi JS console | **PASS** |
| `TC-STU-02` | Student | Schedule | Xem lịch học | Kẹt `Đang tải...` do lỗi JS `Identifier 'ListHelper' has already been declared` | **FAIL** |
| `TC-STU-03` | Student | Attendance | Xem điểm danh | Kẹt `Đang tải...` do lỗi JS `ListHelper` | **FAIL** |
| `TC-STU-04` | Student | Courses | Xem khóa học đã đăng ký | Kẹt `Đang tải...` do lỗi JS `ListHelper` | **FAIL** |
| `TC-STU-05` | Student | Invoices | Xem hóa đơn & chi tiết | Kẹt `Đang tải...` do lỗi JS `ListHelper` | **FAIL** |
| `TC-SEC-01` | Student | Security | Truy cập `/admin/users` bị chặn | Bị chặn và redirect `/error/403` (ghi chú nhỏ: `/error/403` trả 500 JSON) | **PASS** |
| `TC-SEC-02` | Student | Security | Truy cập `/teacher/students` bị chặn | Bị chặn và redirect `/error/403` | **PASS** |
| `TC-SEC-03` | Teacher2 | Security | `teacher2` chỉ thấy hóa đơn của mình | Chỉ thấy hóa đơn của `teacher2` (0), không thấy của `teacher1` | **PASS** |
