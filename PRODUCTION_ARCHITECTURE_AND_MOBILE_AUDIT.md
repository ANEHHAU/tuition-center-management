# Kiểm Toán Toàn Diện Nâng Cao: Kiến Trúc Production, Backup Thuế, Chống Nghẽn Đa Bên & UI Mobile-First

> **Mục tiêu**: Rà soát trung thực 100% những gì đã làm và còn thiếu từ [AUDIT_AND_IMPROVEMENT_PLAN.md](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/AUDIT_AND_IMPROVEMENT_PLAN.md), bổ sung đầy đủ thiết kế **Chống nghẽn / Xung đột đa bên**, **Backup & Tách dữ liệu hành chính/thuế**, **Hạ tầng triển khai mạng + DB Production thực tế**, và **UI/UX Mobile-First** (ưu tiên điện thoại, tương thích iPad & PC).

---

## 1. Đối Chiếu Trung Thực Tiến Độ `AUDIT_AND_IMPROVEMENT_PLAN.md`

### 1.1. Những mục ĐÃ HOÀN THÀNH (Verified)
| Hạng mục | Trạng thái | Ghi chú kiểm chứng |
|---|---|---|
| Fix `MigrationRunner` xóa nhầm `created_by_id` | **XONG** | Đã gỡ `DROP/ADD COLUMN` |
| Fix gian lận `notifyPayment` (chuyển `PENDING` chờ duyệt) | **XONG** | Student chỉ gửi `PENDING`, Teacher/Admin Confirm/Reject |
| Fix IDOR `finalizeInvoice` & `getSessionDetail` | **XONG** | Đã kiểm tra ownership & enrollment/attendance |
| CORS, Security Headers cơ bản, RateLimit chống OOM, ẩn lỗi 500, `JWT_SECRET` env | **XONG** | Còn thiếu CSP đầy đủ & Redis phân tán cho multi-server |
| Khóa cứng 1 `ADMIN` duy nhất vĩnh viễn `ACTIVE` | **XONG** | Chặn ở `AuthService` & `AdminUserService` |
| Bảng `teacher_students` (ban theo từng giáo viên) | **XONG** | HS bị Thầy A ban vẫn học được Cô B |
| `Group.note` & `Session.course_id` | **XONG** | Đã có ở DB, DTO, Service & Form UI |
| Điểm danh `1` (Có mặt) / `0` (Vắng), tách theo `groupId` + `courseId` | **XONG** | Bỏ `EXCUSED`/`CANCELLED`, tính tiền theo buổi có mặt |
| `Invoice` tách theo `(student_id, teacher_id, month, year)` | **XONG** | Không xung đột khi học nhiều thầy cô |
| Import nhanh học sinh từ Excel/Sheet (mật khẩu mặc định/random) | **XONG** | API + Modal dán từ Sheet/Excel |
| DB Indexes cho các bảng chính | **XONG** | Đã gắn index trên entity |
| Bỏ in-memory sort ở `AdminUserService`, sửa N+1 ở `StudentService`, `TeacherService`, `InvoiceRepository` | **XONG** | Đã chạy pass `43/43` tests |
| Bảng `financial_archives` + `deleted_at`/`deleted_by` cơ bản | **XONG 50%** | Mới ghi snapshot khi `finalize`/`payment`, **chưa có** job tự động dọn bảng nóng & chưa có giao diện quản lý/khôi phục |

### 1.2. Những mục TRONG KẾ HOẠCH CŨ NHƯNG CHƯA LÀM / LÀM CHƯA TỚI (Gaps)
1. **Thu hồi JWT ngay lập tức (`token_version`)**: Hiện tại nếu Teacher/Admin ban 1 tài khoản (`INACTIVE`) hoặc user đổi mật khẩu, token JWT cũ vẫn dùng được cho đến khi hết hạn! (Chỉ mới có `UserStatus` check khi load DB trong `JwtAuthenticationFilter`, nhưng đổi mật khẩu không vô hiệu hóa token cũ trên máy kẻ gian).
2. **Tắt Swagger UI ở Production & tạo `application-prod.yml`**: Hiện tại `SecurityConfig` và `application.yml` vẫn mở Swagger mặc định và chưa có profile `prod` riêng (HikariCP, `forward-headers-strategy`, compression, MySQL/PostgreSQL config).
3. **N+1 & In-memory vẫn còn sót**:
   - `CourseService.listByCurrentUser()` & `GroupService.listByCurrentTeacher()`: vẫn gọi `countByCourseId` / `countActiveByGroupId` trong vòng lặp `.map()`.
   - `ReportService.debtReport()`: vẫn tải toàn bộ `Invoice` nợ của hệ thống về RAM rồi mới `groupingBy` và tính tổng (sẽ chậm/OOM khi có hàng trăm nghìn hóa đơn nợ).
   - `JwtAuthenticationFilter`: mỗi request vẫn đánh thẳng vào DB `userRepository.findByUsername(...)` — chưa có cache tầng ngắn hạn.
4. **Flyway Migration**: Hiện vẫn dùng `hibernate.ddl-auto: update` — **nguy hiểm cho Production** (không kiểm soát được rollback/index/alter table lớn). Cần chuyển sang **Flyway** (`db/migration/V1__...`).
5. **Bắt `OptimisticLockingFailureException`**: `Invoice` đã có `@Version`, nhưng `GlobalExceptionHandler` chưa bắt lỗi xung đột đồng thời để báo rõ cho người dùng.
6. **Chưa có Job Archive dữ liệu cũ & Giao diện Quản lý Hành chính / Backup**: Mới chỉ lưu `financial_archives`, chưa có Scheduler định kỳ chuyển dữ liệu cũ (`PAID` > 12 tháng, `audit_logs` > 6 tháng) sang kho lạnh, chưa có màn hình Admin xem `financial_archives` & khôi phục bản ghi xóa mềm, và chưa có script/hướng dẫn Backup DB thực tế.
7. **Giao diện chưa Mobile-First**: Các trang bảng (`students`, `users`, `invoices`, `courses`, `groups`, `sessions`, `attendance`) vẫn thiết kế kiểu desktop `<table>`, bấm trên điện thoại rất khó.

---

## 2. Phân Tích Xung Đột Đa Bên, Concurrency & Chống Nghẽn Stack Lệnh

Khi có nhiều Giáo viên, Admin và hàng chục nghìn Học sinh thao tác cùng lúc (đặc biệt giờ cao điểm đầu buổi học để điểm danh, hoặc cuối tháng chốt hóa đơn):

### 2.1. Các Điểm Xung Đột (Race Conditions) & Cách Khóa An Toàn
| Tình huống xung đột | Hậu quả nếu không xử lý | Giải pháp chuẩn |
|---|---|---|
| **2 tab / 2 thiết bị cùng lưu điểm danh 1 buổi học** | Dễ bị trùng dòng `Attendance` hoặc `DataIntegrityViolationException` | Đặt Unique Constraint `(session_id, student_id)` + cơ chế Upsert an toàn (fetch batch `Map<studentId, Attendance>`, cập nhật hoặc tạo mới trong 1 `@Transactional`). |
| **Giáo viên bấm "Tạo hóa đơn hàng loạt" 2 lần liên tiếp hoặc đang tạo thì có người điểm danh** | Trùng hóa đơn `(student_id, teacher_id, month, year)` gây lỗi 500 hoặc mất chi tiết | Unique Constraint `(student_id, teacher_id, month, year)` + lọc riêng từng học sinh trong transaction con (`REQUIRES_NEW` hoặc catch `DataIntegrityViolationException`), hoặc chạy qua **Async Job / Queue** có khóa idempotency theo `(teacherId, month, year)`. |
| **Admin/Teacher cùng lúc xác nhận 2 payment hoặc Teacher sửa hóa đơn khi Student vừa gửi payment** | Sai lệch `paidAmount` (Lost Update) | Dùng `@Version` (Optimistic Locking) trên `Invoice` + bắt `ObjectOptimisticLockingFailureException` trong `GlobalExceptionHandler` trả HTTP `409 Conflict` kèm thông báo tải lại trang. |
| **Học sinh chuyển nhóm hoặc bị Teacher A khóa trong khi đang có session** | Hóa đơn tháng bị sót hoặc tính nhầm | Hóa đơn & điểm danh bám trực tiếp vào `Attendance(student_id, teacher_id, course_id, group_id, price_snapshot, is_present)`. Dù HS đổi nhóm giữa tháng, các buổi cũ vẫn giữ nguyên `price_snapshot` và tính tiền chính xác. |
| **Thao tác xóa (`DELETE`) xung đột với dữ liệu đang liên kết** | Lỗi khóa ngoại SQL 500 hoặc mất dữ liệu báo cáo thuế | **Cấm Hard Delete** mọi bảng nghiệp vụ. Khi xóa `Course`/`Group`/`User`, kiểm tra ràng buộc và chuyển sang **Soft Delete** (`deleted_at`, `deleted_by`, `status = INACTIVE`) + ghi `financial_archives`. |

### 2.2. Chống Nghẽn Stack Lệnh (Throughput & Latency)
1. **Không giữ Connection DB lâu**: Mọi hàm gọi Cloudinary/Email/Export file nặng phải tách ra ngoài `@Transactional` (nếu mở transaction trong khi chờ network bên thứ 3 sẽ làm cạn Connection Pool HikariCP chỉ trong vài giây).
2. **Batch Write thay vì Save từng dòng**: `AttendanceService.saveAttendance` và `BulkImport` phải dùng `saveAll()` với `spring.jpa.properties.hibernate.jdbc.batch_size=50` và `order_inserts=true`.
3. **Async cho tác vụ nặng**: Dùng `@Async` (ThreadPoolTaskExecutor riêng) hoặc Message Queue (RabbitMQ/Redis Stream khi scale) cho:
   - Tạo hóa đơn hàng loạt cuối tháng (`generateForTeacher`).
   - Ghi `AuditLog` & `FinancialArchive` (không làm chậm response chính của người dùng).
   - Import hàng trăm học sinh từ Sheet.
4. **Pagination bắt buộc mọi nơi**: Không API danh sách nào được phép trả về không giới hạn (`findAll()`). Mọi endpoint list phải có `page` & `size` (max `size = 100`).

---

## 3. Kiến Trúc Tách Dữ Liệu Nóng/Lạnh, Backup & Quản Lý Hành Chính / Thuế

### 3.1. Mô Hình 3 Tầng Dữ Liệu (Không Tràn Rác, Đủ Chứng Từ Thuế)
1. **Tầng 1 — Dữ liệu Ưu tiên / Hoạt động (Hot Tables)**:
   - `users`, `teacher_students`, `courses`, `study_groups`, `sessions`, `attendances`, `invoices`, `payments`.
   - **Quy tắc**: Mọi query nghiệp vụ hằng ngày **chỉ đọc bản ghi `deleted_at IS NULL` và `is_archived = false`**. Bảng luôn gọn nhẹ, query index siêu nhanh (ms).
2. **Tầng 2 — Dữ liệu Xóa Mềm (Soft-Deleted Staging)**:
   - Khi người dùng bấm Xóa (`Course`, `Group`, `Session`, `User`), bản ghi được gắn `deleted_at = NOW()`, `deleted_by = username`, `status = INACTIVE`.
   - Admin có thể **Khôi phục (Restore)** trong vòng 30–90 ngày nếu xóa nhầm.
3. **Tầng 3 — Kho Lưu Trữ Hành Chính & Thuế (Cold Archive: `financial_archives` + Object Storage)**:
   - **Bất biến (Append-Only)**: Lưu toàn bộ snapshot JSON của Hóa đơn đã chốt (`FINALIZED`), Giao dịch tiền (`CONFIRMED` / `REJECTED`), và các bản ghi tài chính bị hủy/chỉnh sửa kèm `fiscal_year`, `fiscal_month`, `teacher_id`, `student_id`, `amount_snapshot`, `reason`, `performed_by`.
   - **Tác vụ tự động hàng tháng (`ArchiveScheduler`)**: Định kỳ ngày 01 hàng tháng lúc 02:00 sáng:
     - Các hóa đơn `PAID` cũ hơn **12 tháng** được đảm bảo đã có bản snapshot trong `financial_archives`, đánh dấu/chuyển sang kho lạnh để không làm nặng bảng `invoices` chính.
     - Các `audit_logs` cũ hơn **6 tháng** được nén/xuất hoặc chuyển sang bảng `audit_logs_archive`.
   - **Nguyên tắc chỉnh sửa hóa đơn đã chốt**: Nếu hóa đơn đã `FINALIZED` mà phát hiện sai, **không sửa đè mất dấu** — phải ghi 1 snapshot bản cũ vào `financial_archives` (`action = AMENDED_BEFORE`) trước khi tạo hóa đơn điều chỉnh hoặc mở lại có lý do bắt buộc.

### 3.2. Chiến Lược Backup Database Thực Tế (Quy tắc 3-2-1)
- **Môi trường Production**: Không bao giờ chỉ dựa vào 1 ổ đĩa VPS.
- **Lịch Backup tự động**:
  1. **Continuous Backup (PITR - Point-in-Time Recovery)**: Bật `WAL Archiving` (nếu dùng PostgreSQL) hoặc `Binary Logs` (nếu dùng MySQL) để có thể khôi phục chính xác tới **từng giây** trước khi xảy ra sự cố.
  2. **Daily Full Snapshot (03:00 AM hàng ngày)**: Chạy script `pg_dump` / `mysqldump --single-transaction` nén `.sql.gz`, mã hóa GPG/AES-256, đẩy tự động lên **Cloudflare R2 / AWS S3** (tạo sẵn script trong `scripts/backup-db.sh`).
  3. **Retention Policy**: Giữ bản backup hàng ngày trong 30 ngày, bản cuối tháng trong 12 tháng, bản cuối năm trong **5–10 năm** (đáp ứng lưu trữ chứng từ kế toán/thuế).
  4. **Diễn tập Restore**: Mỗi tháng 1 lần chạy script restore thử sang DB staging để chắc chắn file backup không bị hỏng.

---

## 4. Kiến Trúc Triển Khai Mạng, Database & Bảo Mật Production (Ngoài Đời Thực)

Đây là kiến trúc chuẩn để chạy thương mại từ **10k → 3–5 triệu người dùng** (tuyệt đối không chạy trực tiếp `localhost` hay lộ cổng DB ra internet):

### 4.1. Sơ Đồ Mạng (Network Topology)
```
[Mobile App / Web Browser]
        │  HTTPS (TLS 1.3)
        ▼
[Cloudflare DNS + WAF + DDoS Protection + Turnstile Bot Check]
        │  Origin SSL (Strict)
        ▼
[Load Balancer / Nginx Reverse Proxy] (Public Subnet - chỉ mở port 80/443)
  - Ép HTTPS, Gzip/Brotli, giới hạn request body (max 10MB)
  - Truyền IP thật qua X-Forwarded-For / X-Real-IP
        │  Internal HTTP (Private Network)
        ▼
[Spring Boot App Cluster (2..N instances, Stateless, Port 8080 nội bộ)]
  - Profile: SPRING_PROFILES_ACTIVE=prod
  - Tắt Swagger UI, bật Actuator /health nội bộ
        ├──────────────────────────────┐
        ▼                              ▼
[Redis Cluster (Port 6379 nội bộ)]   [Managed PostgreSQL / MySQL (Private VPC)]
  - Rate Limit phân tán (Bucket4j)     - Primary (Write) + Read Replicas (Read)
  - Cache User Auth & tokenVersion     - HikariCP Pool (tối đa ~20-50 conn/node)
  - Cache Dashboard / Báo cáo          - Daily Backup -> Cloudflare R2 / AWS S3
```

### 4.2. Đặt Database & Biến Môi Trường Ở Đâu?
1. **Database**:
   - **Giai đoạn 10k–100k users**: Dùng **Managed PostgreSQL 16** (hoặc **Managed MySQL 8.0**) trên Cloud (AWS RDS, DigitalOcean Managed DB, Supabase/Neon Pro, hoặc VPS riêng nằm trong **Private VPC** — tuyệt đối **không mở port 3306/5432 ra `0.0.0.0/0`**).
   - **Giai đoạn 1M–5M users**: Nâng lên Primary + 2 Read Replicas + Partition bảng `attendances`, `sessions`, `audit_logs` theo tháng/năm.
2. **Biến môi trường & Secrets (Không commit lên Git)**:
   - Truyền qua **Environment Variables** của Docker Compose / Kubernetes Secrets / Cloud Secret Manager:
     - `SPRING_PROFILES_ACTIVE=prod`
     - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
     - `JWT_SECRET` (chuỗi ngẫu nhiên tối thiểu 64 ký tự hex/base64)
     - `JWT_EXPIRATION=86400000` (hoặc ngắn hơn nếu dùng Refresh Token)
     - `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`
     - `APP_CORS_ALLOWED_ORIGINS=https://tenmiencuaban.com`
     - `APP_SECURITY_TRUST_PROXY=true` (chỉ bật `true` khi đứng sau Nginx/Cloudflare đã cấu hình chuẩn)
     - `CLOUDINARY_URL` hoặc `S3_ACCESS_KEY` / `S3_SECRET_KEY`
     - `SWAGGER_ENABLED=false` (tắt hoàn toàn Swagger ở `prod`)

---

## 5. Thiết Kế UI/UX Mobile-First Responsive (Điện Thoại Chính → iPad → PC)

Vì giáo viên thường **điểm danh ngay trên điện thoại tại lớp** và học sinh/phụ huynh **90% xem lịch học & học phí trên điện thoại**:

1. **Điều hướng Mobile-First (`layout/main.html`, `sidebar.html`)**:
   - **Trên Điện thoại (`< 768px`)**: Ẩn sidebar cố định; hiển thị **Header gọn** + **Bottom Navigation Bar** cố định ở đáy màn hình với 4–5 nút hay dùng nhất theo từng Role (ví dụ Teacher: *Tổng quan, Lớp học, Điểm danh, Học phí, Học sinh*; Student: *Lịch học, Điểm danh, Học phí, Tài khoản*).
   - **Trên iPad (`768px–1024px`) & Desktop (`> 1024px`)**: Tự động mở rộng sang Sidebar trái + khu vực nội dung rộng rãi.
2. **Thay thế Bảng Cứng bằng Responsive Card / Stack trên Mobile**:
   - Trên màn hình nhỏ (`< 768px`), các danh sách Học sinh, Hóa đơn, Buổi học hiển thị dạng **Card dọc rõ ràng** (Tên, SĐT bấm gọi trực tiếp, Trạng thái badge, Nút thao tác to `min-h-[44px]` dễ chạm bằng ngón tay); trên iPad/PC tự động hiển thị dạng bảng đầy đủ cột.
3. **Điểm danh 1 chạm trên Mobile**:
   - Nút chọn `Có mặt (1)` / `Vắng (0)` dạng **Toggle Pill lớn** bên phải mỗi tên học sinh, chỉ cần 1 chạm ngón cái, có nút **"Tất cả Có mặt"** ở đầu danh sách để giáo viên điểm danh cả lớp 30 em trong 5 giây.
4. **Modal & Form thân thiện Mobile**:
   - Modal trên điện thoại tự động giãn rộng (`w-full mx-2 max-h-[90vh] overflow-y-auto`), input chữ tối thiểu `16px` để iOS Safari không tự động zoom màn hình khi gõ.

---

## 6. Kế Hoạch Triển Khai Tiếp Theo (Phase 4 & Phase 5)

### Phase 4 — Hoàn thiện Backend Chuẩn Thương Mại, Bảo Mật & Hạ tầng Config
- [x] **4.1** Thêm `tokenVersion` vào `User` & kiểm tra trong `JwtAuthenticationFilter` + tăng `tokenVersion` khi đổi mật khẩu / khóa tài khoản (`INACTIVE`).
- [x] **4.2** Bắt `ObjectOptimisticLockingFailureException` trong `GlobalExceptionHandler` (HTTP `409 Conflict`), thêm `Content-Security-Policy` & tắt Swagger ở `application-prod.yml`.
- [x] **4.3** Xử lý nốt N+1 & In-memory ở `CourseService`, `GroupService`, `ReportService.debtReport` (dùng SQL aggregate `GROUP BY` + `SUM`).
- [x] **4.4** Hoàn thiện **Archive & Backup**:
  - Tạo `ArchiveScheduler` (tự động archive hóa đơn `PAID` cũ).
  - Tạo file cấu hình `application-prod.yml`, `Dockerfile`, `docker-compose.prod.yml`, `deploy/nginx.conf`, và script `scripts/backup-db.sh`.

### Phase 5 — Nâng cấp Giao diện Mobile-First Responsive (Điện thoại → iPad → PC)
- [x] **5.1** Nâng cấp `layout/main.html` & `static/css/style.css`: thêm **Mobile Bottom Navigation Bar** theo role + tối ưu font 16px & touch target ≥ 44px.
- [x] **5.2** Nâng cấp nút **✓ Tất cả có mặt (1)** trên màn hình điểm danh (`teacher/attendance.html`) hỗ trợ thao tác 1 chạm trên điện thoại.
- [x] **5.3** Chạy lại toàn bộ `.\mvnw.cmd test` (`43/43 PASSED`, `BUILD SUCCESS`) + commit & push.
