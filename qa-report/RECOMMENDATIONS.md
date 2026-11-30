# ĐỀ XUẤT KHẮC PHỤC (RECOMMENDATIONS)

1. **[Critical] Sửa lỗi HTTP 500 tại `GET /api/admin/attendance?sessionId=1` (`BUG-01`)**
   - Kiểm tra stack trace trong server log cho endpoint `/api/admin/attendance`. Đảm bảo xử lý null-safe hoặc lazy-loading (DTO projection) khi serialize danh sách điểm danh.

2. **[High] Import `ApiClient` trên `/student/dashboard` (`BUG-02`)**
   - Kiểm tra thứ tự `<script>` trong template `student/dashboard.html` để đảm bảo file định nghĩa `ApiClient` được load trước `/js/student/dashboard.js`.

3. **[High] Hiển thị thông báo lỗi khi `POST /api/auth/login` trả về 401 (`BUG-03`)**
   - Trong JS xử lý form `/login`, bắt response `401` từ `/api/auth/login` và render thông báo `"Sai tài khoản hoặc mật khẩu"` lên UI.

4. **[Medium] Cấu hình trang 404 cho các route không tồn tại (`BUG-04`)**
   - Trong `SecurityConfig`, tách riêng xử lý lỗi cho `/api/**` (trả về JSON 401) và các web route thông thường (redirect `/login` hoặc trả về trang 404 HTML thân thiện).

5. **[Medium] Bổ sung tìm kiếm theo `username` ở `/admin/users` (`BUG-05`)**
   - Cập nhật query tìm kiếm user trong repository/service để `LIKE` thêm trường `username` bên cạnh `fullName`, `email`, `phone`.

6. **[Low] Hoàn thiện UI thêm mới user (`/admin/users`) và biểu đồ (`/admin/reports`) (`BUG-06`, `BUG-07`)**
   - Thay thế alert placeholder bằng modal tạo user (với role chỉ cho phép `TEACHER` / `STUDENT`) và tích hợp thư viện biểu đồ (Chart.js) cho `/admin/reports`.
