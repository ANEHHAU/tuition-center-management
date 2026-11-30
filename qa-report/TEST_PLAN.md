# Kế Hoạch Kiểm Thử Toàn Diện End-to-End (`TEST_PLAN.md`)

- **Dự án**: `tuition-center-management` (Spring Boot 3.4.3 + Thymeleaf + Tailwind CSS + JWT)
- **Môi trường kiểm thử**: Server Spring Boot chạy độc lập trên database kiểm thử H2 In-Memory (`jdbc:h2:mem:qadb;MODE=MySQL`) với profile `dev` (`DataSeeder` tạo sẵn dữ liệu mẫu an toàn).
- **URL Kiểm thử**: `http://localhost:8080`
- **Công cụ kiểm thử**: Chrome Browser Agent (thao tác thực tế trên giao diện, kiểm tra Console, Network, Screenshots)
- **Tài khoản kiểm thử**:
  - `ADMIN`: `admin` / `admin123`
  - `TEACHER`: `teacher1` / `123456`, `teacher2` / `123456`
  - `STUDENT`: `student1` / `123456`, `student2` / `123456`

## Phạm vi kiểm thử
1. **Xác thực & Bảo mật**: Đăng nhập (hợp lệ/sai/trống), Đăng ký, Đăng xuất, Truy cập trái phép chéo role qua URL, Phân quyền dữ liệu cùng role (Teacher 1 vs Teacher 2, Student 1 vs Student 2), Profile & Đổi mật khẩu.
2. **Role ADMIN**: Trang chủ (`/admin`), Quản lý người dùng (`/admin/users` - tìm kiếm, lọc, tạo, khóa/mở khóa, bảo vệ Admin duy nhất), Khóa học (`/admin/courses`), Nhóm (`/admin/groups`, `/admin/group-detail`), Buổi học (`/admin/sessions`), Điểm danh (`/admin/attendance`), Hóa đơn (`/admin/invoices`, `/admin/invoice-detail`), Báo cáo (`/admin/reports`), Nhật ký hệ thống (`/admin/audit-log`).
3. **Role TEACHER**: Dashboard (`/teacher`), Khóa học (`/teacher/courses`, `/teacher/course-form`), Nhóm (`/teacher/groups`, `/teacher/group-form`, `/teacher/group-detail` + note + public link), Học sinh (`/teacher/students`, `/teacher/student-detail` + Modal tạo mới + Import nhanh từ Sheet/Excel + Ban/Khôi phục học sinh theo giáo viên), Buổi học (`/teacher/sessions`, `/teacher/session-form`), Điểm danh (`/teacher/attendance` chỉ 1/0 + nút Tất cả có mặt), Hóa đơn (`/teacher/invoices`, `/teacher/invoice-detail` + duyệt/từ chối thanh toán `PENDING`), Báo cáo (`/teacher/reports`).
4. **Role STUDENT**: Dashboard (`/student/dashboard`), Lịch học (`/student/schedule`), Chi tiết buổi học (`/student/session-detail`), Điểm danh (`/student/attendance`), Khóa học (`/student/courses`), Hóa đơn & gửi báo thanh toán (`/student/invoices`, `/student/invoice-detail`).
5. **Public & Error Pages**: Link công khai nhóm (`/public/schedule/{token}`), Trang 404 (`/khong-ton-tai`), Trang `/profile`.
6. **Luồng nghiệp vụ liên role (E2E Cross-Role)**:
   - Admin tạo Teacher → Teacher tạo Course & Group (có `note`) & Học sinh (hoặc Import từ Sheet) → Teacher tạo Session → Teacher điểm danh `1` (Có mặt) / `0` (Vắng) → Teacher tạo & chốt Invoice → Student xem lịch học, điểm danh, hóa đơn & gửi thông báo thanh toán (`PENDING`) → Teacher duyệt thanh toán (`CONFIRMED`) → Kiểm tra số dư nợ & báo cáo doanh thu.
   - Kiểm tra học sinh bị Teacher 1 ban (`INACTIVE`) vẫn học bình thường với Teacher 2.
7. **Responsive & Độ ổn định**:
   - Desktop `1920x1080`, Laptop `1366x768`, Tablet `768x1024`, Mobile `390x844` (kiểm tra Mobile Bottom Nav, tràn ngang, modal, touch target).
   - Double-click nút lưu, nút Back, refresh trang, Console errors, Network 4xx/5xx.
