# Tuition Center Management — Tổng quan tính năng

> Spring Boot 3 · Thymeleaf · MySQL · JWT · Tailwind CSS

---

## 🔐 Auth chung (mọi role)
- Đăng nhập / Đăng xuất (JWT stateless)
- Xem & cập nhật hồ sơ cá nhân (tên, email, SĐT, avatar)
- Đổi mật khẩu
- Upload avatar (Cloudinary)

---

## 👑 Admin

### Giao diện
Sidebar: Dashboard · Users · Courses · Groups · Sessions · Attendance · Invoices · Reports · Audit Log

### Tính năng
| Nhóm | Chi tiết |
|---|---|
| **Users** | Xem danh sách, tìm kiếm/lọc, thêm/sửa/xoá tài khoản (Admin / Teacher / Student), khoá/mở tài khoản |
| **Courses** | Thêm/sửa/xoá môn học, đặt trạng thái (active/inactive) |
| **Groups** | Tạo/sửa/xoá lớp học, gán giáo viên, xem danh sách học sinh trong lớp |
| **Sessions** | Tạo/sửa/huỷ buổi học, gắn với lớp & môn |
| **Attendance** | Xem điểm danh theo buổi/lớp, lọc theo trạng thái |
| **Invoices** | Xem tất cả hoá đơn, xem chi tiết từng hoá đơn & thanh toán |
| **Reports** | Báo cáo doanh thu, báo cáo công nợ học sinh |
| **Audit Log** | Xem lịch sử thao tác của tất cả người dùng (ai làm gì, lúc nào) |

---

## 👨‍🏫 Teacher

### Giao diện
Sidebar: Dashboard · Courses · Groups · Sessions · Attendance · Students · Invoices · Reports

### Tính năng
| Nhóm | Chi tiết |
|---|---|
| **Dashboard** | Tổng quan: số lớp, số học sinh, buổi học sắp tới |
| **Courses** | Xem môn học được phân công |
| **Groups** | Xem/quản lý lớp do mình phụ trách, xem chi tiết thành viên |
| **Sessions** | Tạo/sửa/huỷ buổi học cho lớp của mình |
| **Attendance** | Điểm danh học sinh theo buổi (có mặt / vắng / trễ) |
| **Students** | Xem danh sách học sinh, thêm học sinh mới, tạo tài khoản nhanh, gán vào lớp/khoá |
| **Student detail** | Xem thông tin chi tiết từng học sinh + lịch sử học |
| **Invoices** | Xem hoá đơn của các lớp mình dạy, xem chi tiết |
| **Reports** | Báo cáo doanh thu & công nợ theo lớp/khoá của mình |

---

## 🎓 Student

### Giao diện
Sidebar: Dashboard · Courses · Schedule · Attendance · Invoices

### Tính năng
| Nhóm | Chi tiết |
|---|---|
| **Dashboard** | Tổng quan: lớp đang học, buổi học sắp tới, trạng thái học phí |
| **Courses** | Xem các khoá/lớp đang & đã tham gia |
| **Schedule** | Xem lịch học cá nhân theo tuần |
| **Session detail** | Xem chi tiết buổi học |
| **Attendance** | Xem lịch sử điểm danh của bản thân |
| **Invoices** | Xem danh sách hoá đơn, chi tiết & trạng thái thanh toán |

---

## 🌐 Public (không cần đăng nhập)
- Xem lịch học qua **public link** (giáo viên tạo link chia sẻ, không cần tài khoản)

---

## ⚙️ Hệ thống / Kỹ thuật
- **Rate Limiting** — giới hạn request theo IP (Bucket4j)
- **AOP Audit Log** — tự động ghi log thao tác quan trọng
- **Data Seeder** — tự seed tài khoản mẫu khi DB trống
- **Migration Runner** — tự chạy migration schema khi khởi động
- **Phân trang + Tìm kiếm + Sắp xếp** — dùng chung fragment Thymeleaf
- **JWT Filter** — xác thực stateless mọi request API
- **Cloudinary** — lưu trữ ảnh avatar
- **REST API + Swagger UI** — tại `/swagger-ui.html`
- **H2 in-memory** — dùng cho test, MySQL cho production

---

## 👤 Tài khoản mẫu
| Role | Username | Password |
|---|---|---|
| Admin | `admin` | `admin123` |
| Teacher | `teacher1` | `123456` |
| Student | `student1` | `123456` |
