# BÁO CÁO KIỂM THỬ TOÀN DIỆN & BẢO MẬT (QA & SECURITY REPORT)

**Dự án**: `tuition-center-management` | **Ngày**: 2026-12-01 | **Trạng thái**: **100% PASS**

## 1. Khắc phục Lỗ hổng Java/Spring CVEs (2025–2026)
- **Spring Boot**: Nâng cấp `3.4.3` → **`3.5.16`** (Spring WebMVC `6.2.19`, Tomcat `10.1.55`, Spring Security `6.5.11`, Jackson `2.21.4`) — vá các CVE mới: `CVE-2026-40972` (DevTools RCE), `CVE-2025-41249` (MethodSecurity bypass), `CVE-2026-41845` (JavaScriptUtils XSS), `CVE-2026-55957` (Tomcat JNDIRealm).
- **MySQL Connector/J**: Nâng cấp `9.1.0` → **`9.7.0`** (vá `CVE-2025-30706`); bổ sung `allowLoadLocalInfile=false&autoDeserialize=false`.
- **Apache HttpClient**: Override `4.5.13` → **`4.5.14`** (vá `CVE-2020-13956` từ `cloudinary-http45`).
- **Build & Runtime**: Cấu hình `<excludeDevtools>true</excludeDevtools>`, tắt devtools trên `prod`, bổ sung `@PreAuthorize("hasRole('ADMIN')")` toàn bộ Admin Controllers, `window.escapeHtml()` chống Stored XSS toàn hệ thống, `RateLimitFilter` configurable.

## 2. Kiểm thử DB & Backend (`FullSystemDbBeValidationAndCrudTest` + Suite)
- **Kết quả**: **44/44 Tests PASS** (0 failures, 0 errors).
- **Phạm vi**: Xóa sạch DB → Kiểm tra validation từng input (400 Bad Request, không 500) → Tạo **12 GV, 35 HS, 15 Khóa học, 20 Nhóm, 45 Ghi danh, 50 Buổi học, 30+ Điểm danh (1/0), 10+ Hóa đơn, 10+ Thanh toán** → Edit → Soft Delete → Re-add cùng tên → RBAC/IDOR (403) → SQLi (`' OR '1'='1`) → JWT `tokenVersion` revocation (401).

## 3. Kiểm thử Chrome E2E (P1 Auth/Admin, P2 Teacher, P3 Student/Security)
- **P1 (Auth & Admin)**: `404`/`403` HTML, inline login error, Dashboard số liệu thật, `/admin/users` (Modal Add/Edit, Validation, XSS escaped, Pagination 30 users), `/admin/courses` & `/admin/course-form` (Modal Chọn GV, Edit, Delete, Re-add), `/admin/groups` & `/admin/group-detail` (Validation ngày, Note, Public link, Delete, Re-add), `/admin/attendance?sessionId=1` (nút `✓ Tất cả có mặt (1)`, 1/0), `/admin/invoice-detail`, `/admin/reports`, `/admin/audit-log` → **PASS** (đã sửa lỗi nhỏ `invoiceCount` hiển thị `0 HĐ` trên Dashboard/Reports).
- **P2 (Teacher)**: Dashboard, Courses, Students, Groups, Sessions, Attendance, Invoices, Reports → **PASS**.
- **P3 (Student & Security)**: Dashboard (`3` khóa, `3` nhóm, `56` buổi), Schedule, Attendance (`44` buổi), Courses, Invoices (`1.715.877 ₫`), `student1` truy cập `/admin/users` & `/teacher/students` bị chặn `/error/403`, Mobile `390x844` hiển thị bottom nav, không tràn ngang → **PASS**.
