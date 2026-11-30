# MỨC ĐỘ BAO PHỦ CHỨC NĂNG (FEATURE COVERAGE)

| STT | Nhóm chức năng | Trạng thái kiểm thử | Ghi chú thực tế |
| :---: | :--- | :---: | :--- |
| 1 | Authentication (`/login`, `/register`, `/`) | **Đã kiểm thử** | 4 PASS, 1 FAIL (`TC-AUTH-03` không hiện lỗi khi sai mật khẩu) |
| 2 | Admin — Quản lý người dùng (`/admin/users`) | **Đã kiểm thử** | Tìm kiếm thiếu `username` (`TC-ADM-01`), nút Thêm mới chưa làm (`TC-ADM-02`) |
| 3 | Admin — Khóa học & Nhóm (`/admin/courses`, `/admin/group-form`) | **Đã kiểm thử** | PASS, có trường `Ghi chú nhóm` |
| 4 | Admin — Buổi học & Điểm danh (`/admin/sessions`, `/admin/attendance`) | **Đã kiểm thử** | `/admin/sessions` PASS; `/admin/attendance?sessionId=1` bị HTTP 500 |
| 5 | Admin — Hóa đơn, Báo cáo, Audit Log | **Đã kiểm thử** | Hóa đơn & Audit Log PASS; `/admin/reports` đang là placeholder |
| 6 | Teacher — Toàn bộ luồng (Dashboard, Courses, Groups, Students, Sessions, Attendance, Invoices, Reports) | **Đã kiểm thử** | **10/10 PASS**, nút `Tất cả có mặt (1)` và chỉ có `1`/`0` hoạt động đúng |
| 7 | Student — Dashboard, Lịch học, Điểm danh, Khóa học, Hóa đơn | **BLOCKED** | Bị chặn do dính session `teacher1` và lỗi `ApiClient is not defined` trên `/student/dashboard` |
| 8 | Security — Phân quyền URL & cô lập dữ liệu | **BLOCKED** | Chưa kiểm thử được do không logout/login sang `student1` và `teacher2` |
| 9 | Responsive UI (390x844, 768x1024, 1366x768, 1920x1080) | **Đã kiểm thử** | **4/4 PASS**, mobile bottom nav hiển thị chuẩn, không tràn ngang |
| 10 | Stability (404, Console/Network errors) | **Đã kiểm thử** | `/non-existent-page` trả 401 JSON thay vì 404; `/teacher*` không có lỗi JS/500 |
