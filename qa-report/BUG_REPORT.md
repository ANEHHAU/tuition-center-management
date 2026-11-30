# BÁO CÁO LỖI (BUG REPORT)

Tổng hợp các lỗi thực tế phát hiện được trong quá trình kiểm thử E2E bằng Chrome Browser Agent trên `http://localhost:8080`.

---

## Mức độ Critical

### BUG-01: Lỗi HTTP 500 khi tải điểm danh của Admin (`/api/admin/attendance?sessionId=1`)
- **Test Case**: `TC-ADM-06`
- **Mức độ**: Critical
- **Mô tả**: Khi Admin truy cập `/admin/attendance?sessionId=1`, API `GET http://localhost:8080/api/admin/attendance?sessionId=1` trả về **HTTP 500** và giao diện hiển thị `"Lỗi tải điểm danh."` với bảng trống.
- **Tác động**: Admin không thể xem hoặc kiểm tra điểm danh của buổi học.

---

## Mức độ High

### BUG-02: `ReferenceError: ApiClient is not defined` trên `/student/dashboard`
- **Test Case**: `TC-STU-01`
- **Mức độ**: High
- **Mô tả**: Khi mở `/student/dashboard`, browser console báo lỗi `Error loading stats ReferenceError: ApiClient is not defined` tại `/js/student/dashboard.js:21`, dẫn đến trang không tải được dữ liệu thống kê.
- **Tác động**: Trang dashboard của học sinh bị lỗi JS ngay khi tải.

### BUG-03: Đăng nhập sai mật khẩu không hiển thị thông báo lỗi trên UI
- **Test Case**: `TC-AUTH-03`
- **Mức độ**: High
- **Mô tả**: Khi nhập `admin` / `wrongpass` và bấm đăng nhập, `POST /api/auth/login` trả về **HTTP 401**, nhưng giao diện `/login` không hiển thị bất kỳ thông báo lỗi nào cho người dùng.
- **Tác động**: Người dùng không biết lý do đăng nhập thất bại.

---

## Mức độ Medium

### BUG-04: Truy cập URL không tồn tại (`/non-existent-page`) trả về HTTP 401 JSON thay vì trang 404
- **Test Case**: `TC-STAB-01`
- **Mức độ**: Medium
- **Mô tả**: Khi truy cập `http://localhost:8080/non-existent-page`, server trả về HTTP `401` với raw JSON `{"message": "Yêu cầu đăng nhập hoặc token không hợp lệ/đã hết hạn"}` thay vì trang lỗi 404 thân thiện.

### BUG-05: Tìm kiếm người dùng trên `/admin/users` không tìm theo `username`
- **Test Case**: `TC-ADM-01`
- **Mức độ**: Medium
- **Mô tả**: Tìm kiếm `"teacher1"` trên `/admin/users` trả về `0` kết quả (`"Không tìm thấy dữ liệu."`), mặc dù tài khoản `teacher1` tồn tại trong bảng (hiển thị dưới tên `Nguyễn Văn An`).

---

## Mức độ Low / Incomplete Features

### BUG-06: Nút `"Thêm mới"` trên `/admin/users` chưa hoàn thiện
- **Test Case**: `TC-ADM-02`
- **Mức độ**: Low (Incomplete)
- **Mô tả**: Click `"Thêm mới"` trên `/admin/users` chỉ hiện JS alert `"Chức năng thêm mới user đang được phát triển."`

### BUG-07: Trang `/admin/reports` chỉ mới là placeholder
- **Test Case**: `TC-ADM-08`
- **Mức độ**: Low (Incomplete)
- **Mô tả**: Nội dung trang `/admin/reports` hiển thị `"Tính năng Biểu đồ & Thống kê chi tiết đang được phát triển trong Phase tiếp theo."` thay vì biểu đồ/bảng số liệu thực tế.
