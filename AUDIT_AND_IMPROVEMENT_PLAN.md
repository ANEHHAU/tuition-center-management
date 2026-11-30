# Báo Cáo Kiểm Tra Toàn Diện & Kế Hoạch Cải Tiến (`tuition-center-management`)

> **Mục tiêu tài liệu**: Tổng hợp toàn bộ lỗi logic, lỗ hổng bảo mật, điểm thiếu so với yêu cầu nghiệp vụ, giải pháp lưu trữ/xóa bản ghi chuẩn kế toán-thuế, và kiến trúc mở rộng từ **10.000 người dùng → 3–5 triệu người dùng** trước khi tiến hành sửa code.

---

## 1. Các Lỗi Nghiêm Trọng Hiện Có (Critical Bugs — Phải sửa ngay)

### 1.1. Mất dữ liệu tự động mỗi lần khởi động server (`MigrationRunner.java`)
- **Vị trí**: `src/main/java/com/tuition/config/MigrationRunner.java` (dòng 25–31).
- **Lỗi**: Mỗi lần ứng dụng khởi động, `MigrationRunner` chạy lệnh:
  ```sql
  ALTER TABLE users DROP COLUMN created_by_id;
  ALTER TABLE users ADD COLUMN created_by_id BIGINT;
  ```
- **Hậu quả**: **Xóa sạch toàn bộ dữ liệu `created_by_id` trong bảng `users`** sau mỗi lần restart server! Giáo viên mất quyền quản lý toàn bộ học sinh mình đã tạo.
- **Khắc phục**: Xóa bỏ đoạn `DROP/ADD COLUMN` này; dùng **Flyway** hoặc **Liquibase** để quản lý migration an toàn theo version.

### 1.2. Lỗ hổng gian lận tài chính: Học sinh tự xác nhận đã đóng tiền (`StudentService.java`)
- **Vị trí**: `StudentInvoiceController.java` (`POST /api/student/invoices/{id}/notify-payment`) → `StudentService.notifyPayment()`.
- **Lỗi**: Học sinh gửi request với `amount` bất kỳ (thậm chí số âm hoặc `999999999`), hệ thống **tạo `Payment` và cộng thẳng vào `invoice.paidAmount`, chuyển hóa đơn sang `PAID`** mà không cần Giáo viên/Admin xác nhận!
- **Khắc phục**: Tách riêng trạng thái thanh toán (`PENDING_CONFIRMATION`, `CONFIRMED`, `REJECTED`). Học sinh chỉ được gửi yêu cầu báo chuyển khoản ở trạng thái `PENDING` (kèm ảnh bill nếu cần), tuyệt đối không cộng vào `paidAmount` cho đến khi Giáo viên/Admin duyệt.

### 1.3. Lỗ hổng IDOR (Truy cập/Thao tác chéo dữ liệu người khác)
1. **`TeacherInvoiceController.finalizeInvoice` (`POST /api/teacher/invoices/{id}/finalize`)**: Không kiểm tra `currentUser`, gọi thẳng `invoiceService.finalize(id)` → Giáo viên A có thể chốt hóa đơn của Giáo viên B.
2. **`StudentService.getSessionDetail`**: Không kiểm tra học sinh có thuộc nhóm/buổi học đó không → Học sinh bất kỳ có thể xem chi tiết buổi học của lớp khác qua `sessionId`.
3. **`TeacherStudentController.findStudentByEmailOrPhone`**: Cho phép tìm kiếm thông tin cá nhân (tên, SĐT, email, địa chỉ, ghi chú) của bất kỳ học sinh nào toàn hệ thống mà không giới hạn/che bớt thông tin nhạy cảm.

### 1.4. Xung đột Hóa đơn & Thanh toán khi Học sinh học nhiều Giáo viên
- **Vị trí**: `Invoice.java` (`@UniqueConstraint(columnNames = {"student_id", "month", "year"})`), `InvoiceService.java`, `PaymentService.java`.
- **Lỗi**:
  1. 1 học sinh chỉ có **1 hóa đơn/tháng cho toàn hệ thống**. Nếu học sinh học cả Thầy A và Cô B trong cùng tháng: Thầy A tạo hóa đơn sẽ gộp luôn buổi của Cô B; Cô B bấm tạo hóa đơn sẽ bị lỗi *"Hóa đơn đã tồn tại"*.
  2. `InvoiceService.getById` và `PaymentService.record` kiểm tra `invoice.getStudent().getCreatedById().equals(currentUser.getId())` → Nếu Thầy A tạo tài khoản học sinh, Cô B dạy học sinh đó **không thể xem hóa đơn hoặc thu tiền**.
  3. `InvoiceService.generateForTeacher` chỉ query `findByRoleAndCreatedById(STUDENT, teacherId)` → Bỏ sót học sinh do Admin hoặc Giáo viên khác tạo nhưng đang học lớp của mình.
- **Khắc phục**: Hóa đơn phải tách theo **`(student_id, teacher_id, month, year)`** (hoặc theo **`(student_id, course_id, month, year)`** tùy mô hình thu tiền theo từng thầy cô hay từng khóa). Kiểm tra quyền dựa trên `invoice.teacherId` (hoặc `course.teacherId`), KHÔNG dựa trên `student.createdById`.

### 1.5. Sai logic tính tiền buổi vắng (`InvoiceService.java`)
- **Vị trí**: `InvoiceService.java` (dòng 87–96).
- **Lỗi**: Hiện đang code `case ABSENT: shouldCharge = true;` (nghỉ không phép vẫn tính tiền), và vẫn tồn tại `EXCUSED`, `CANCELLED`.
- **Yêu cầu mới**: Điểm danh chỉ lưu `1` (Có mặt — tính tiền) và `0` (Vắng — không tính tiền), bỏ nghỉ có phép / đi muộn.

---

## 2. Đối chiếu Chi Tiết Yêu Cầu Nghiệp Vụ (Còn thiếu / Cần bổ sung)

| STT | Yêu cầu của bạn | Hiện trạng trong code | Cần làm gì |
|---|---|---|---|
| 1 | **Chỉ có 1 tài khoản ADMIN duy nhất & vĩnh viễn ACTIVE** | `AdminUserService` cho phép tạo thêm `ADMIN`, cho phép đổi `role` user khác thành `ADMIN`, và `DataSeeder` tạo admin theo điều kiện | Khóa cứng ở Service & DB: không cho tạo `Role.ADMIN` qua API, không cho `updateRole` thành `ADMIN`, không cho sửa `status` của Admin thành `INACTIVE` hoặc xóa |
| 2 | **Trạng thái `ACTIVE` / `INACTIVE` riêng theo từng Giáo viên** (HS bị thầy A ban vẫn học được cô B) | Chỉ có `User.status` toàn cục. `TeacherService.softDeleteStudent` khóa luôn `User.status = INACTIVE` toàn hệ thống | Tạo bảng **`teacher_students`** (`id`, `teacher_id`, `student_id`, `status` [`ACTIVE`/`INACTIVE`], `note`, `created_at`, `updated_at`). Giáo viên chỉ ban/kích hoạt trên bảng này; `User.status` toàn cục chỉ Admin quản lý |
| 3 | **Các trường tài khoản**: username, password, role, fullName, email, phone, address, note, avatarUrl | `User.java` đã có đủ các cột. Tuy nhiên `TeacherService.createStudent` chưa lưu `address`, `note`, `avatarUrl` | Cập nhật `TeacherService.createStudent` & form UI để nhận đủ `address`, `note`, `avatarUrl` |
| 4 | **Tạo nhanh HS từ Sheet/Excel** (paste hoặc upload file, có mật khẩu mặc định hoặc nút Random) | **Chưa có** | Bổ sung API `POST /api/teacher/students/bulk-import` (và Admin) + UI cho phép paste từ Excel/Google Sheet hoặc upload `.xlsx`/`.csv`, chọn mật khẩu mặc định hoặc tự sinh random & xuất danh sách TK/MK vừa tạo |
| 5 | **Group bổ sung trường `note`** | `Group.java` và `GroupRequest.java` **chưa có** trường `note` | Thêm `note` (`TEXT`) vào `Group`, `GroupRequest`, `GroupResponse` và form tạo/sửa Group |
| 6 | **Điểm danh đơn giản chỉ 1 (Có mặt) và 0 (Vắng)**, bỏ phép/muộn | `AttendanceStatus` đang dùng enum `PRESENT`, `ABSENT`, `EXCUSED`, `CANCELLED` | Chuyển `Attendance` dùng `is_present` (`TINYINT(1)` / `BOOLEAN`: `1` = Có mặt, `0` = Vắng) hoặc enum 2 giá trị; cập nhật UI điểm danh dạng toggle/checkbox 1/0 nhanh |
| 7 | **Tách điểm danh & tính tiền chỉ cần `group_id`, `course_id`**, không bó buộc `Enrollment` joinDate/leaveDate | `AttendanceService.getStudentsToAttend` đang lọc chặt theo `Enrollment.joinDate` và `leaveDate` | Cho phép điểm danh linh hoạt theo danh sách HS đang thuộc `group` (hoặc thêm nhanh HS vào buổi học), và bảng `attendances` lưu trực tiếp `course_id`, `group_id`, `teacher_id`, `student_id`, `session_id`, `price_snapshot` để tính tiền trực tiếp cực nhanh không cần join qua `Enrollment` |
| 8 | **Session có `date`, `startTime`, `endTime`, `courseId`, `groupId`, `updatedAt`** | `Session.java` có `group_id`, `date`, `startTime`, `endTime`, `updatedAt` nhưng **thiếu `course_id` trực tiếp** | Bổ sung cột `course_id` (và `teacher_id` nếu cần index nhanh) trực tiếp trên bảng `sessions` |
| 9 | **Hóa đơn có hỗ trợ học sinh chuyển nhóm / học nhiều nhóm** | Nếu tính trực tiếp từ `Attendance` (có `course_id`, `group_id`, `price_snapshot`, `is_present = 1`) thì HS đổi nhóm hay học 3 nhóm vẫn cộng đúng từng buổi đã đi | Tách `Invoice` theo `(student_id, teacher_id, month, year)`, tính tổng từ `attendances` có `is_present = 1` thuộc `teacher_id` đó trong tháng |
| 10 | **CRUD đầy đủ cho Admin & Teacher, Read-only cho Student** | Đã có phần lớn, nhưng thiếu sửa/xóa an toàn cho Payment/Invoice, thiếu Group `note`, thiếu bulk import | Hoàn thiện đầy đủ và chuẩn hóa phân quyền theo ownership |

---

## 3. Vấn Đề Xóa Bản Ghi, Chống Tràn Rác & Lưu Trữ Thuế / Kế Toán

Hiện tại hệ thống chỉ đổi `status = INACTIVE` trên cùng bảng chính (`users`, `courses`, `study_groups`), nhưng **chưa có cơ chế tách dữ liệu rác/cũ và bảo toàn chứng từ tài chính**. Nếu chạy lâu dài với hàng triệu bản ghi, bảng chính sẽ phình to và chậm dần.

### Nguyên tắc thiết kế chuẩn thương mại:
1. **Không bao giờ xóa vật lý (Hard Delete) dữ liệu tài chính & lịch sử điểm danh** (`invoices`, `invoice_details`, `payments`, `attendances`, `audit_logs`) để phục vụ **kiểm toán, đối soát công nợ và khai báo thuế**.
2. **Bất biến hóa chứng từ (Immutable Financial Ledger)**:
   - Khi `Invoice` đã ở trạng thái `FINALIZED` hoặc đã phát sinh `Payment`, **cấm sửa/xóa**. Nếu có sai sót nghiệp vụ, phải tạo **bút toán điều chỉnh / hóa đơn bù trừ (Credit/Debit Note)** hoặc **hủy hóa đơn (VOID)** kèm lý do và lưu vết `AuditLog`.
   - `InvoiceDetail` phải snapshot luôn `course_name`, `group_name`, `teacher_name`, `price` tại thời điểm xuất hóa đơn (tránh việc sửa tên khóa/giá khóa làm sai lệch hóa đơn cũ khi kiểm tra thuế).
3. **Tách bảng Hoạt động (Hot Data) vs Bảng Lưu trữ (Archive / Cold Data)** để không tràn rác:
   - **Soft Delete có thời hạn**: Thêm `deleted_at` (nullable) và `deleted_by` cho `users`, `courses`, `study_groups`, `sessions`. Mọi query nghiệp vụ mặc định lọc `deleted_at IS NULL`.
   - **Tác vụ Archive định kỳ (Scheduled Job)**: Dữ liệu cũ (ví dụ `attendances`, `sessions`, `invoices`, `audit_logs` đã chốt quá 12–24 tháng, hoặc bản ghi `deleted_at` quá 90 ngày) được **di chuyển sang bảng lưu trữ** (`attendances_archive`, `invoices_archive`, `audit_logs_archive`) hoặc xuất ra **Object Storage (S3/MinIO dạng Parquet/JSON nén)** + bảng tra cứu thuế riêng.
   - **Backup tự động**: Thiết lập `mysqldump` / Percona XtraBackup (hoặc Managed DB Snapshot hàng ngày + Binary Log Point-in-Time Recovery) lưu sang cloud storage tách biệt.

---

## 4. Kiểm Tra Bảo Mật, Lỗi Hổng Java/Spring & Chống Spam/Bot

### 4.1. Phiên bản & CVE Dependencies (`pom.xml`)
- **Hiện tại**: `Spring Boot 3.4.3`, `Java 17`, `JJWT 0.12.6`, `cloudinary-http45 1.38.0`, `bucket4j-core 8.10.1`, `springdoc-openapi-starter-webmvc-ui 2.8.13`, `mysql-connector-j` (theo BOM 3.4.3).
- **Khuyến nghị kiểm tra & nâng cấp**:
  - `Spring Boot 3.4.3` cần kiểm tra cập nhật lên bản patch mới nhất của nhánh `3.4.x` (hoặc `3.5.x`) để vá các CVE gần đây của `spring-webmvc`, `spring-security`, `tomcat-embed-core`, `jackson-databind`.
  - Tích hợp **OWASP Dependency-Check** hoặc **Trivy / GitHub Dependabot** vào CI/CD để quét CVE tự động mỗi tuần.
  - `cloudinary-http45` dùng Apache HttpClient 4.5 (đã cũ), nên kiểm tra cập nhật bản mới nhất hoặc tách upload qua Pre-signed URL để giảm tải server.

### 4.2. Các Lỗ Hổng Bảo Mật Trong Code Hiện Tại
| Mức độ | Lỗ hổng | Vị trí | Cách khắc phục |
|---|---|---|---|
| **Nghiêm trọng** | **Student tự đánh dấu đã thanh toán** | `StudentService.notifyPayment()` | Chuyển sang trạng thái `PENDING`, chỉ Giáo viên/Admin xác nhận mới cộng `paidAmount` |
| **Nghiêm trọng** | **IDOR trên Hóa đơn & Buổi học** | `TeacherInvoiceController.finalizeInvoice`, `StudentService.getSessionDetail` | Kiểm tra ownership chặt chẽ ở mọi endpoint |
| **Cao** | **CORS mở toàn bộ (`*`) + `allowCredentials(true)`** | `SecurityConfig.java` | Chỉ allow đúng domain frontend thật (`https://tenmien.com`), tắt `*` |
| **Cao** | **JWT Secret hardcode trong `application.yml`** | `application.yml` dòng 33 | Bắt buộc đọc từ Biến môi trường (`JWT_SECRET`), không commit secret lên Git |
| **Cao** | **RateLimitFilter gây OOM + Bypass bằng `X-Forwarded-For`** | `RateLimitFilter.java` | Dùng **Redis + Bucket4j** (tự expire key), chỉ tin `X-Forwarded-For` khi đứng sau Reverse Proxy cấu hình `server.forward-headers-strategy=native` |
| **Cao** | **Thiếu Rate Limit & Chống Bot cho Login/Register** | `AuthController` (`/api/auth/login`, `/register`) | Thêm Rate Limit riêng cho `/login` (vd: 5 lần/phút/IP + khóa tạm tài khoản khi sai 5 lần) và tích hợp **Cloudflare Turnstile / Google reCAPTCHA** cho `/register`, `/login` |
| **Trung bình** | **JWT lưu trong `localStorage` (dễ bị XSS)** | `templates/auth/login.html` | Chuyển sang `HttpOnly; Secure; SameSite=Lax` Cookie + Refresh Token |
| **Trung bình** | **Không thu hồi được JWT khi User bị khóa/đổi mật khẩu** | `JwtService`, `JwtAuthenticationFilter` | Thêm `token_version` trong bảng `users` (hoặc Redis blacklist), khi ban/đổi MK thì tăng `token_version` |
| **Trung bình** | **Lộ Swagger UI & Exception nội bộ ở Production** | `SecurityConfig.java`, `GlobalExceptionHandler.java` | Tắt Swagger ở profile `prod`; không trả `ex.getMessage()` thô ở handler lỗi 500; sửa message lỗi `DataIntegrityViolationException` cho đúng từng trường hợp |
| **Thấp** | **Thiếu Security Headers** | `SecurityConfig.java` | Bật `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `HSTS` |

---

## 5. Kiến Trúc Mở Rộng Quy Mô: 10.000 Users → 3–5 Triệu Users

### 5.1. Các Điểm Nghẽn Hiệu Năng Hiện Tại (Sẽ sập ở 10k–100k+ users)
1. **Load toàn bộ bảng vào RAM để sort/group bằng Java**:
   - `AdminUserService.searchUsers`: Khi sort theo `name`, gọi `userRepository.findAll(spec)` (load hết toàn bộ user vào RAM rồi sort Java!).
   - `TeacherService.searchStudentsWithGroups`: Load hết enrollments + students vào RAM rồi filter/sort/paginate Java.
   - `ReportService.debtReport`: Load toàn bộ hóa đơn chưa thanh toán của cả hệ thống vào RAM rồi `Collectors.groupingBy`!
   - **Giải pháp**: Đẩy toàn bộ `WHERE`, `GROUP BY`, `SUM`, `ORDER BY`, `LIMIT/OFFSET` (hoặc **Keyset/Cursor Pagination**) xuống SQL. Để sort theo tên tiếng Việt nhanh trong DB, tách thêm cột `first_name` / `last_name_sort` được index sẵn!
2. **N+1 Queries dày đặc**:
   - `AttendanceService.getStudentsToAttend` & `saveAttendance`: Query từng học sinh trong vòng lặp `for`.
   - `StudentService.getAttendanceStats` & `getAttendanceHistory`: Vòng lặp lồng `Enrollment` → `Session` → `Attendance`.
   - `CourseService.listByCurrentUser`, `GroupService.listByCurrentTeacher`: Gọi `countByCourseId` / `countActiveByGroupId` trong `.map()`.
   - **Giải pháp**: Dùng 1 câu SQL/JPQL `JOIN` hoặc `IN (...)` hoặc `@EntityGraph` / DTO Projection.
3. **Query DB kiểm tra User trên MỌI request (`JwtAuthenticationFilter`)**:
   - Mỗi API request đều gọi `userDetailsService.loadUserByUsername(username)` đánh thẳng vào MySQL.
   - **Giải pháp**: Cache thông tin xác thực & `status`/`tokenVersion` trên **Redis** (TTL 5–15 phút, invalidate ngay khi user bị ban hoặc đổi quyền).

### 5.2. Lộ Trình Hạ Tầng theo Giai đoạn
- **Giai đoạn 1 (10.000 – 50.000 users)**:
  - Bổ sung **Database Indexes** bắt buộc cho tất cả khóa ngoại & cột hay filter:
    - `users(role, status)`, `users(phone)`, `users(last_name_sort)`
    - `teacher_students(teacher_id, student_id, status)`
    - `courses(teacher_id, status)`
    - `study_groups(teacher_id, course_id, status)`
    - `sessions(group_id, date)`, `sessions(course_id, date)`
    - `attendances(session_id, student_id)`, `attendances(student_id, recorded_at)`
    - `invoices(teacher_id, month, year, status)`, `invoices(student_id, year, month)`
    - `audit_logs(entity_type, entity_id, performed_at)`
  - Cấu hình **HikariCP** connection pool chuẩn, bật Gzip/Brotli compression, tối ưu Tomcat threads / Virtual Threads (nếu nâng lên Java 21).
  - Bổ sung **Redis** cho: Rate Limiting phân tán + Cache User Auth + Cache Dashboard stats.
- **Giai đoạn 2 (100.000 – 1.000.000 users)**:
  - **MySQL Read/Write Splitting**: 1 Master (ghi) + 1–2 Read Replicas (đọc báo cáo, lịch học, danh sách).
  - **Async Processing (RabbitMQ / Kafka / Spring Batch)**: Tách các tác vụ nặng như *Tạo hóa đơn hàng loạt cuối tháng*, *Import Excel hàng ngàn học sinh*, *Ghi Audit Log* chạy bất đồng bộ qua Queue, không block HTTP thread.
  - **Table Partitioning**: Phân vùng (Partition by Range) theo `year/month` cho các bảng tăng trưởng nhanh nhất: `attendances`, `sessions`, `audit_logs`, `public_link_access`.
- **Giai đoạn 3 (3.000.000 – 5.000.000 users)**:
  - **Horizontal Scaling**: Nhiều instance Spring Boot Stateless sau Load Balancer (Nginx / Cloud ALB).
  - **Database Sharding** (theo `teacher_id` hoặc `tenant_id` / vùng) hoặc chuyển sang Distributed SQL / PostgreSQL Citus.
  - **CDN + Pre-signed Upload**: Ảnh/tài liệu upload thẳng từ trình duyệt lên S3/Cloudinary qua Pre-signed URL, không đi qua server Java.
  - **Cold Storage Archive**: Tự động đẩy dữ liệu > 12–24 tháng sang Data Warehouse / S3 để giữ bảng chính luôn gọn nhẹ.

---

## 6. Thứ Tự Thực Hiện Đề Xuất (Roadmap Sửa Đổi An Toàn)

1. **Phase 1 — Vá lỗi nghiêm trọng & Bảo mật nền tảng**:
   - Xóa đoạn drop column nguy hiểm trong `MigrationRunner.java`, cài đặt **Flyway**.
   - Fix `StudentService.notifyPayment` (chuyển sang cơ chế chờ duyệt), fix IDOR ở `TeacherInvoiceController` & `StudentService.getSessionDetail`.
   - Sửa `SecurityConfig` (CORS, headers, tắt Swagger prod), đưa `JWT_SECRET` ra env, nâng cấp `RateLimitFilter` (chống leak RAM, chống spoof IP, thêm limit cho `/login` & `/register`).
2. **Phase 2 — Chuẩn hóa Database & Nghiệp vụ cốt lõi**:
   - Khóa cứng **1 Admin duy nhất vĩnh viễn Active**.
   - Tạo bảng **`teacher_students`** để hỗ trợ trạng thái `ACTIVE`/`INACTIVE` độc lập theo từng giáo viên.
   - Thêm `Group.note`, thêm `course_id` vào `Session`, đơn giản hóa điểm danh `1 / 0`.
   - Sửa logic `Invoice` tách theo `(student_id, teacher_id, month, year)`, tính tiền trực tiếp theo buổi có mặt (`1`), tách `attendances` khỏi ràng buộc cứng `Enrollment`.
   - Thêm tính năng **Import nhanh học sinh từ Sheet/Excel** (mật khẩu mặc định / random).
3. **Phase 3 — Tối ưu Hiệu năng & Lưu trữ (10k → 3–5M users)**:
   - Thêm toàn bộ DB Indexes, xóa hết N+1 queries và Java in-memory sort/group.
   - Tích hợp Redis (Cache + Rate Limit), Soft-delete (`deleted_at`) + Archive tables cho dữ liệu cũ & chứng từ thuế.
   - Viết bộ Unit Test & Integration Test bao phủ toàn bộ luồng thanh toán, phân quyền đa giáo viên và tính tiền.
