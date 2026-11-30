# Danh Sách Test Case End-to-End (`TEST_CASES.md`)

| Test ID | Role | Module | Chức năng | Dữ liệu kiểm thử | Kết quả mong đợi |
|---|---|---|---|---|---|
| TC-AUTH-01 | Public | Auth | Truy cập `/` và `/login` | - | Hiển thị form đăng nhập, không lỗi console |
| TC-AUTH-02 | Public | Auth | Đăng nhập sai mật khẩu | `admin` / `wrongpass` | Báo lỗi 401/thông báo tiếng Việt, không vào được hệ thống |
| TC-AUTH-03 | Public | Auth | Đăng nhập bỏ trống | `""` / `""` | Validation ngăn submit hoặc báo lỗi |
| TC-AUTH-04 | Public | Auth | Đăng ký tài khoản mới `/register` | User mới hợp lệ & user trùng | Tạo thành công hoặc báo trùng username |
| TC-AUTH-05 | All | Security | Truy cập trang không tồn tại `/not-found-xyz` | - | Hiển thị trang lỗi 404 hoặc xử lý gọn, không crash |
| TC-SEC-01 | STUDENT | Security | Học sinh truy cập chéo `/admin/users` & `/teacher/students` | `student1` | Bị chặn/redirect về login hoặc báo không có quyền |
| TC-SEC-02 | TEACHER | Security | Giáo viên truy cập chéo `/admin/users` & `/api/admin/users` | `teacher1` | Bị từ chối 403 / redirect |
| TC-SEC-03 | TEACHER | Security | Teacher 2 xem/sửa khóa học/nhóm/hóa đơn của Teacher 1 | `teacher2` | Không thấy dữ liệu của Teacher 1, API trả lỗi 400/403 |
| TC-ADM-01 | ADMIN | Dashboard | Đăng nhập `admin` & xem `/admin` | `admin` / `admin123` | Vào `/admin`, hiển thị menu Admin đầy đủ |
| TC-ADM-02 | ADMIN | Users | Tìm kiếm, lọc, phân trang `/admin/users` | Từ khóa `Nguyễn`, filter role | Lọc đúng, phân trang hoạt động |
| TC-ADM-03 | ADMIN | Users | Bảo vệ Admin duy nhất (không tạo thêm Admin, không khóa Admin) | Thử tạo/khóa `admin` | Hệ thống chặn thao tác khóa/tạo thêm Admin |
| TC-ADM-04 | ADMIN | Courses/Groups | Xem & tạo khóa học/nhóm mới ở `/admin/courses`, `/admin/groups` | Tên khóa, giá, `note` nhóm | Lưu thành công, reload vẫn còn |
| TC-ADM-05 | ADMIN | Sessions/Att | Xem `/admin/sessions`, `/admin/attendance` | Chọn buổi học | Hiển thị chỉ 2 trạng thái `Có mặt (1)` / `Vắng (0)` |
| TC-ADM-06 | ADMIN | Invoices/Reports | Xem `/admin/invoices`, `/admin/reports`, `/admin/audit-log` | - | Tải dữ liệu đầy đủ, không lỗi JS/500 |
| TC-TCH-01 | TEACHER | Dashboard | Đăng nhập `teacher1` & xem `/teacher` | `teacher1` / `123456` | Hiển thị thống kê tổng quan của teacher1 |
| TC-TCH-02 | TEACHER | Courses | Tạo, sửa khóa học (`/teacher/courses`, `/teacher/course-form`) | `Toán QA Test`, giá `120000` | Lưu thành công, hiện trong danh sách |
| TC-TCH-03 | TEACHER | Groups | Tạo nhóm có `note`, xem `/teacher/group-detail`, tạo public link | Nhóm `QA-G1`, note `Nhóm test` | Lưu được `note`, public link mở được |
| TC-TCH-04 | TEACHER | Students | Tạo mới 1 học sinh + Import nhanh từ Sheet (random/default pass) | Dán 2 dòng học sinh | Tạo thành công, hiển thị username & pass |
| TC-TCH-05 | TEACHER | Students | Ban/khôi phục học sinh theo giáo viên | Ban 1 học sinh | Trạng thái đổi thành `INACTIVE` với teacher1 |
| TC-TCH-06 | TEACHER | Sessions | Tạo buổi học mới (`/teacher/session-form`, `/teacher/sessions`) | Ngày hôm nay, giờ học | Tạo thành công, đồng bộ sang lịch học |
| TC-TCH-07 | TEACHER | Attendance | Điểm danh 1/0 & nút `Tất cả có mặt (1)` (`/teacher/attendance`) | Chọn buổi học, lưu điểm danh | Chỉ có `Có mặt (1)` & `Vắng (0)`, lưu thành công, reload giữ nguyên |
| TC-TCH-08 | TEACHER | Invoices | Tạo hóa đơn tháng, chốt hóa đơn (`finalize`) | Tháng hiện tại | Tạo & chốt thành công |
| TC-TCH-09 | TEACHER | Reports | Xem báo cáo doanh thu & công nợ (`/teacher/reports`) | - | Hiển thị đúng số liệu |
| TC-STU-01 | STUDENT | Dashboard | Đăng nhập `student1` & xem `/student/dashboard` | `student1` / `123456` | Hiển thị thông tin học tập của student1 |
| TC-STU-02 | STUDENT | Schedule | Xem lịch học (`/student/schedule`) & chi tiết (`/student/session-detail`) | - | Hiển thị các buổi học đúng lớp |
| TC-STU-03 | STUDENT | Attendance | Xem lịch sử điểm danh (`/student/attendance`) | Filter trạng thái | Chỉ có filter `Có mặt (1)` / `Vắng (0)` |
| TC-STU-04 | STUDENT | Courses | Xem danh sách khóa học (`/student/courses`) | - | Hiển thị khóa đang học |
| TC-STU-05 | STUDENT | Invoices | Xem hóa đơn & gửi thông báo thanh toán (`/student/invoices`, `/student/invoice-detail`) | Gửi số tiền hợp lệ | Trạng thái payment là `PENDING` (chờ duyệt), `paidAmount` chưa tự tăng |
| TC-E2E-01 | Cross-Role | Luồng tổng | Teacher1 duyệt payment `PENDING` -> Student1 reload kiểm tra | Duyệt payment vừa gửi | `paidAmount` tăng đúng, trạng thái hóa đơn cập nhật |
| TC-E2E-02 | Cross-Role | Multi-Teacher | HS học 2 GV, bị Teacher1 ban vẫn đăng nhập xem được lớp Teacher2 | `student1` | Vẫn đăng nhập & xem được lịch/hóa đơn của Teacher2 |
| TC-UI-01 | All | Responsive | Kiểm tra giao diện `1920x1080`, `1366x768`, `768x1024`, `390x844` | Resize viewport | Mobile hiện Bottom Nav, không bị che nút, không vỡ layout |
| TC-STAB-01 | All | Stability | Profile `/profile`, sửa thông tin, nút Back, 404, Console & Network | - | Không JS uncaught error, không HTTP 500 |
