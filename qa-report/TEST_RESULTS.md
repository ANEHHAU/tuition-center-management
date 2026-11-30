# KẾT QUẢ KIỂM THỬ E2E (TEST RESULTS)

- **Ngày kiểm thử**: 2026-11-30
- **Môi trường**: `http://localhost:8080` (Spring Boot `dev` profile, H2 in-memory DB với `NON_KEYWORDS=MONTH,YEAR;MODE=MySQL`)
- **Công cụ**: Chrome Browser Agent (E2E UI + Console + Network)

## Tổng hợp kết quả

| Trạng thái | Số lượng |
| :--- | :---: |
| **PASS** | 20 |
| **FAIL** | 3 |
| **INCOMPLETE / PARTIAL** | 3 |
| **BLOCKED** | 8 |
| **Tổng số đã kiểm thử / ghi nhận** | **34** |

---

## Chi tiết từng Test Case

### 1. Authentication (`TC-AUTH-01` – `TC-AUTH-05`)

| Test ID | Role | Module | Kết quả mong đợi | Kết quả thực tế | Trạng thái | Bằng chứng |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `TC-AUTH-01` | Guest | Auth | Truy cập `/` redirect về `/login` | Redirect về `http://localhost:8080/login` (HTTP 200) | **PASS** | `step_2.png` |
| `TC-AUTH-02` | Guest | Auth | Submit form trống hiện lỗi validation | Hiện HTML5 tooltip `"Please fill out this field."` | **PASS** | `step_4.png` |
| `TC-AUTH-03` | Guest | Auth | Đăng nhập sai (`admin`/`wrongpass`) hiện thông báo lỗi | `POST /api/auth/login` trả về **HTTP 401**, nhưng UI không hiển thị thông báo lỗi | **FAIL** | `step_6.png` |
| `TC-AUTH-04` | Guest | Auth | `/register` hiển thị form đăng ký với role | Hiển thị đầy đủ form đăng ký (`STUDENT`, `TEACHER`) | **PASS** | `step_8.png` |
| `TC-AUTH-05` | Admin | Auth | Đăng nhập `admin`/`admin123` redirect về `/admin` | Redirect thành công về `/admin` dashboard | **PASS** | `step_10.png` |

### 2. Admin Role (`TC-ADM-01` – `TC-ADM-09`)

| Test ID | Role | Module | Kết quả mong đợi | Kết quả thực tế | Trạng thái | Bằng chứng |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `TC-ADM-01` | Admin | Users | Danh sách user + tìm kiếm `"teacher1"` | Hiển thị 14 users, nhưng tìm `"teacher1"` trả về `0` kết quả (chỉ tìm theo name/email/phone, không tìm theo `username`) | **FAIL** | `step_15.png` |
| `TC-ADM-02` | Admin | Users | Không thể tạo ADMIN thứ 2 | Nút `"Thêm mới"` hiện alert `"Chức năng thêm mới user đang được phát triển."` | **INCOMPLETE** | `step_17.png` |
| `TC-ADM-03` | Admin | Courses | Danh sách khóa học | Hiển thị 4 khóa học (`Toán 9 cơ bản`, `Toán 9 nâng cao`, `Lý 10`, `Hóa 11`) | **PASS** | `step_19.png` |
| `TC-ADM-04` | Admin | Groups | Form nhóm có trường `note` (ghi chú) | Có textarea `"Ghi chú nhóm"` (`Ghi chú về lớp/nhóm học...`) | **PASS** | `step_21.png` |
| `TC-ADM-05` | Admin | Sessions | Danh sách buổi học | Hiển thị danh sách buổi học + bộ lọc (HTTP 200) | **PASS** | `step_24.png` |
| `TC-ADM-06` | Admin | Attendance | Điểm danh chỉ có `1` (Có mặt) và `0` (Vắng) | `/admin/attendance?sessionId=1` gọi `GET /api/admin/attendance?sessionId=1` bị **HTTP 500**, hiển thị `"Lỗi tải điểm danh."` | **FAIL** | `step_28.png` |
| `TC-ADM-07` | Admin | Invoices | Danh sách hóa đơn | Hiển thị 10 hóa đơn | **PASS** | `step_30.png` |
| `TC-ADM-08` | Admin | Reports | Biểu đồ & thống kê doanh thu | Có tabs và nút `"Tải Excel"`, nhưng nội dung là placeholder `"Tính năng Biểu đồ & Thống kê chi tiết đang được phát triển trong Phase tiếp theo."` | **INCOMPLETE** | `step_32.png` |
| `TC-ADM-09` | Admin | Audit Log | Danh sách audit log | Trang tải HTTP 200, hiển thị `"Không có dữ liệu log."` (0 entries) | **PASS** | `step_34.png` |

### 3. Teacher Role (`TC-TCH-01` – `TC-TCH-10`)

| Test ID | Role | Module | Kết quả mong đợi | Kết quả thực tế | Trạng thái | Bằng chứng |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `TC-TCH-01` | Teacher | Dashboard | Redirect về `/teacher` dashboard | Hiển thị dashboard `Nguyễn Văn An · TEACHER` (2 khóa, 3 nhóm, 10 HS) | **PASS** | `step_6.png` |
| `TC-TCH-02` | Teacher | Courses | Danh sách khóa học của giáo viên | Hiển thị `Toán 9 cơ bản`, `Toán 9 nâng cao` | **PASS** | `step_8.png` |
| `TC-TCH-03` | Teacher | Course Form | Tạo khóa học mới `Test Course QA` (50.000đ) | Alert `"Lưu thành công!"`, khóa học mới xuất hiện trong danh sách | **PASS** | `step_12.png` |
| `TC-TCH-04` | Teacher | Groups | Danh sách nhóm học | Hiển thị 3 nhóm (`Toán 9 NC`, `Toán 9A`, `Toán 9B`) | **PASS** | `step_14.png` |
| `TC-TCH-05` | Teacher | Group Form | Form nhóm có trường `note` (ghi chú) | Có textarea `Ghi chú nhóm` | **PASS** | `step_16.png` |
| `TC-TCH-06` | Teacher | Students | Danh sách học sinh & xem chi tiết | Hiển thị 10 HS; click `Chi tiết` mở `/teacher/student-detail?id=5` đầy đủ thông tin | **PASS** | `step_20.png` |
| `TC-TCH-07` | Teacher | Sessions | Danh sách buổi học | Hiển thị 78 buổi học (4 trang) | **PASS** | `step_22.png` |
| `TC-TCH-08` | Teacher | Attendance | Nút `Tất cả có mặt (1)` và chỉ có `1`/`0` | Có nút `✓ Tất cả có mặt (1)` và chỉ có 2 tùy chọn `Có mặt (1)` / `Vắng (0)` | **PASS** | `step_26.png` |
| `TC-TCH-09` | Teacher | Invoices | Danh sách hóa đơn của giáo viên | Trang tải HTTP 200 với bộ lọc tháng/năm/trạng thái | **PASS** | `step_28.png` |
| `TC-TCH-10` | Teacher | Reports | Báo cáo doanh thu giáo viên | Hiển thị `Tổng Doanh Thu: 0 đ` và bảng theo khóa học | **PASS** | `step_30.png` |

### 4. Student Role (`TC-STU-01` – `TC-STU-05`) & Security (`TC-SEC-01` – `TC-SEC-03`)

| Test ID | Role | Module | Kết quả mong đợi | Kết quả thực tế | Trạng thái | Bằng chứng |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `TC-STU-01` | Student | Dashboard | Redirect về `/student/dashboard` | **BLOCKED**: Dính session `teacher1` từ browser context trước (`/login` & `/logout` redirect về `/teacher`), và `/student/dashboard` báo lỗi JS `ReferenceError: ApiClient is not defined` tại `dashboard.js:21` | **BLOCKED** | Console log |
| `TC-STU-02` | Student | Schedule | Xem lịch học | Không thể thực hiện do không logout/login sang `student1` được | **BLOCKED** | - |
| `TC-STU-03` | Student | Attendance | Xem điểm danh | Không thể thực hiện do không logout/login sang `student1` được | **BLOCKED** | - |
| `TC-STU-04` | Student | Courses | Xem khóa học đã đăng ký | Không thể thực hiện do không logout/login sang `student1` được | **BLOCKED** | - |
| `TC-STU-05` | Student | Invoices | Xem hóa đơn & gửi thông báo thanh toán PENDING | Không thể thực hiện do không logout/login sang `student1` được | **BLOCKED** | - |
| `TC-SEC-01` | Student | Security | Truy cập `/admin/users` bị 403/redirect | Không thể thực hiện do không login được `student1` | **BLOCKED** | - |
| `TC-SEC-02` | Student | Security | Truy cập `/teacher/students` bị 403/redirect | Không thể thực hiện do không login được `student1` | **BLOCKED** | - |
| `TC-SEC-03` | Teacher2 | Security | `teacher2` chỉ thấy hóa đơn của mình | Không thể thực hiện do không logout được `teacher1` | **BLOCKED** | - |

### 5. Responsive UI (`TC-UI-01a` – `TC-UI-01d`) & Stability (`TC-STAB-01` – `TC-STAB-02`)

| Test ID | Role | Module | Kết quả mong đợi | Kết quả thực tế | Trạng thái | Bằng chứng |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| `TC-UI-01a` | Teacher | Responsive | Mobile `390x844` có bottom nav, không tràn ngang | Hiển thị mobile bottom nav (`Trang chủ`, `Nhóm`, `Điểm danh`, `Học sinh`, `Học phí`), `bodyWidth: 384px` | **PASS** | `step_5_shot_1.png` |
| `TC-UI-01b` | Teacher | Responsive | Tablet `768x1024` hiển thị gọn | Grid 2 cột, sidebar hiển thị, `bodyWidth: 768px` | **PASS** | `step_5_shot_2.png` |
| `TC-UI-01c` | Teacher | Responsive | Laptop `1366x768` hiển thị chuẩn | Grid 4 cột, sidebar hiển thị, `bodyWidth: 1366px` | **PASS** | `step_5_shot_3.png` |
| `TC-UI-01d` | Teacher | Responsive | Desktop `1920x1080` hiển thị chuẩn | Grid 4 cột, sidebar hiển thị, `bodyWidth: 1920px` | **PASS** | `step_5_shot_4.png` |
| `TC-STAB-01` | Any | Stability | Truy cập `/non-existent-page` trả về trang 404 | Trả về **HTTP 401** raw JSON `{"message": "Yêu cầu đăng nhập hoặc token không hợp lệ/đã hết hạn"}` | **FAIL** | Network/Response |
| `TC-STAB-02` | Teacher | Stability | Không có lỗi JS console hoặc HTTP 500 trên `/teacher*` | `0` lỗi JS console, `0` lỗi HTTP 500 | **PASS** | Console log |
