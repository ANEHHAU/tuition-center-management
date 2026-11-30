# Tiến Độ Sửa Đổi & Hướng Dẫn Bàn Giao (`PROGRESS_AND_HANDOFF.md`)

> **Cách dùng cho phiên chat mới**:
> Chỉ cần nhắn: *"Đọc file `tuition-center-management/PROGRESS_AND_HANDOFF.md` và `tuition-center-management/AUDIT_AND_IMPROVEMENT_PLAN.md`, giữ nguyên toàn bộ yêu cầu gốc và làm tiếp từ mục chưa xong (`[ ]`)."*

---

## 1. Prompt Yêu Cầu Gốc (Bất Biến — Không được làm sai lệch)

- **Hệ thống**: Java Spring Boot `tuition-center-management` quản lý dạy thêm với 3 quyền: `ADMIN`, `TEACHER`, `STUDENT`.
- **Tài khoản & Phân quyền**:
  - Chỉ có **1 tài khoản ADMIN duy nhất của chủ hệ thống, vĩnh viễn `ACTIVE`** (không tạo thêm Admin, không khóa/xóa Admin). Admin có toàn quyền CRUD mọi thứ.
  - Tài khoản `TEACHER` và `STUDENT` có option `ACTIVE` / `INACTIVE` (mặc định `ACTIVE`).
  - **Trạng thái học sinh theo từng giáo viên**: 1 học sinh có thể học với 2 hoặc nhiều thầy cô. Nếu bị Thầy A ban (`INACTIVE` với Thầy A), học sinh vẫn học bình thường với Cô B.
  - Các trường tài khoản: `username`, `password`, `role`, `fullName`, `email`, `phone`, `address`, `note`, `avatarUrl` (link ảnh).
  - **Import nhanh học sinh từ Excel/Sheet**: nhập/dán danh sách thông tin học sinh để tạo nhanh tài khoản với mật khẩu mặc định hoặc nút random mật khẩu.
- **Khóa học, Nhóm, Buổi học**:
  - Mỗi khóa học (`Course`) thuộc riêng 1 giáo viên, có tên, giá mỗi buổi (`pricePerSession`).
  - Mỗi nhóm (`Group`) thuộc 1 khóa học, có danh sách học sinh và **bổ sung trường `note`**.
  - 1 học sinh có thể học nhiều nhóm hoặc đổi nhóm mà vẫn tính tiền đúng.
  - Buổi học (`Session`): có `date`, `startTime`, `endTime`, `courseId`, `groupId`, `updatedAt`, dùng để điểm danh và xem lịch học.
- **Điểm danh & Tính tiền đơn giản hóa**:
  - Điểm danh chỉ có **Có mặt (`1`)** hoặc **Vắng (`0`)** (không cần nghỉ có phép, không phân biệt đi muộn).
  - Tách điểm danh & tính tiền theo `groupId`, `courseId` (và `teacherId`, `studentId`, `sessionId`, `priceSnapshot`) để tính tiền theo từng buổi có mặt, không bó buộc cứng vào ngày join/leave gây rắc rối khi học nhiều nhóm hoặc đổi nhóm.
  - Tính học phí mỗi tháng từ giá × số buổi có mặt, xem doanh thu, công nợ từng tháng. Học sinh chỉ có quyền xem (lịch học, các buổi đi/nghỉ, học phí nợ và gửi thông báo thanh toán chờ duyệt).
- **Xóa bản ghi, Backup & Thuế**:
  - Không xóa sạch dữ liệu tài chính/lịch sử điểm danh; tách riêng dữ liệu đang hoạt động (hot) với dữ liệu đã xóa mềm / lưu trữ cũ (archive) để không tràn rác bảng chính, đảm bảo đối soát thuế & kiểm toán.
- **Quy mô & Bảo mật thương mại**:
  - Chịu tải trước mắt **10.000 người dùng**, hướng tới **3–5 triệu người dùng** (DB indexes, bỏ N+1 & load-all-in-memory, cache, phân vùng).
  - Bảo mật chuẩn thương mại: chống spam/bot, rate limit an toàn, fix IDOR, fix gian lận thanh toán, không lộ secret/lỗi hệ thống.

---

## 2. Trạng Thái Thực Hiện (Checklist)

### Phase 1 — Vá lỗi nghiêm trọng & Bảo mật nền tảng (HOÀN THÀNH)
- [x] **1.0** Tạo file kiểm toán [AUDIT_AND_IMPROVEMENT_PLAN.md](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/AUDIT_AND_IMPROVEMENT_PLAN.md) và file theo dõi `PROGRESS_AND_HANDOFF.md`
- [x] **1.1** Fix [MigrationRunner.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/config/MigrationRunner.java) (đã xóa lệnh `DROP COLUMN created_by_id` gây mất dữ liệu mỗi lần restart)
- [x] **1.2** Fix lỗ hổng gian lận `notifyPayment`: thêm [PaymentStatus.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/entity/PaymentStatus.java), cập nhật [Payment.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/entity/Payment.java), [PaymentResponse.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/dto/PaymentResponse.java), [PaymentRepository.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/repository/PaymentRepository.java), [StudentService.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/service/StudentService.java), [PaymentService.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/service/PaymentService.java), [TeacherInvoiceController.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/controller/TeacherInvoiceController.java), [AdminInvoiceController.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/controller/AdminInvoiceController.java), và thêm `@Version` vào [Invoice.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/entity/Invoice.java)
- [x] **1.3** Fix IDOR ở [TeacherInvoiceController.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/controller/TeacherInvoiceController.java) + [InvoiceService.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/service/InvoiceService.java) (`finalize`) và [StudentService.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/service/StudentService.java) (`getSessionDetail`)
- [x] **1.4** Bảo mật [SecurityConfig.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/config/SecurityConfig.java), [RateLimitFilter.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/security/RateLimitFilter.java), [GlobalExceptionHandler.java](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/java/com/tuition/exception/GlobalExceptionHandler.java), [application.yml](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/src/main/resources/application.yml)

### Phase 2 — Chuẩn hóa Database & Nghiệp vụ cốt lõi (HOÀN THÀNH)
- [x] **2.1** Khóa cứng **1 tài khoản ADMIN duy nhất & vĩnh viễn ACTIVE** (ở `AdminUserService` & `AuthService`)
- [x] **2.2** Tạo bảng & entity `teacher_students` (`TeacherStudent`, `TeacherStudentRepository`) để quản lý trạng thái `ACTIVE`/`INACTIVE` của học sinh **độc lập theo từng giáo viên**
- [x] **2.3** Thêm `Group.note` (`Group`, `GroupRequest`, `GroupResponse`, UI) và thêm `course_id` trực tiếp vào `Session`
- [x] **2.4** Đơn giản hóa điểm danh `1` (Có mặt) / `0` (Vắng), bỏ `EXCUSED`/`CANCELLED`, tách tính tiền theo `groupId` + `courseId` + `teacherId`
- [x] **2.5** Sửa `Invoice` tách theo `(student_id, teacher_id, month, year)` để học sinh học nhiều thầy cô không xung đột hóa đơn
- [x] **2.6** Thêm tính năng **Import nhanh học sinh từ Excel/Sheet** (mật khẩu mặc định hoặc nút random) cho Teacher & Admin

### Phase 3 — Hiệu năng (10k → 3–5M users), Lưu trữ Thuế & Test (HOÀN THÀNH)
- [x] **3.1** Thêm DB Indexes cho toàn bộ bảng chính (`users`, `teacher_students`, `courses`, `study_groups`, `sessions`, `attendances`, `invoices`, `payments`, `audit_logs`)
- [x] **3.2** Xóa bỏ N+1 queries và load-all-in-memory (`AdminUserService.searchUsers`, `TeacherService.searchStudentsWithGroups`, `ReportService.debtReport`, `StudentService`, `AttendanceRepository`, `EnrollmentRepository`, `InvoiceRepository`)
- [x] **3.3** Soft-delete (`deleted_at`, `deleted_by`) + Archive/Cold table (`financial_archives`, `ArchiveService`, `AdminArchiveController`) & Snapshot bất biến cho hóa đơn/thuế
- [x] **3.4** Chạy toàn bộ test (`.\mvnw.cmd test`) và kiểm tra khởi động ứng dụng (`43/43 PASSED`, `BUILD SUCCESS`)

---

## 3. Nhật ký thay đổi
- `2026-11-30`: Hoàn thành kiểm toán toàn dự án → [AUDIT_AND_IMPROVEMENT_PLAN.md](file:///C:/Users/Admin1/Downloads/MomMana/tuition-center-management/AUDIT_AND_IMPROVEMENT_PLAN.md).
- `2026-11-30`: **Hoàn thành Phase 1** (1.1–1.4) và **Phase 2** (2.1–2.6) + **Phase 3.1** (DB Indexes). Bổ sung `username` vào `StudentWithGroupsResponse`.
- `2026-11-30`: **Hoàn thành UI & Phase 3.2–3.4**: cập nhật giao diện điểm danh 1/0, `Group.note`, duyệt/từ chối thanh toán `PENDING`, modal Import nhanh từ Sheet/Excel; xóa N+1/in-memory queries ở `AdminUserService`, `TeacherService`, `StudentService`, `InvoiceRepository`; thêm bảng `financial_archives` + `ArchiveService` + `AdminArchiveController` và `deleted_at`/`deleted_by`. Chạy full test `.\mvnw.cmd test` → **43/43 PASSED** (`BUILD SUCCESS`).
