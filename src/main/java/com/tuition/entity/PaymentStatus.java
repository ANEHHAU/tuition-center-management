package com.tuition.entity;

/**
 * Trạng thái xác nhận giao dịch thanh toán.
 * - PENDING: Học sinh mới báo chuyển khoản, chờ Giáo viên/Admin xác nhận (chưa cộng vào paidAmount).
 * - CONFIRMED: Đã xác nhận thu tiền hợp lệ.
 * - REJECTED: Bị từ chối (sai số tiền / chưa nhận được tiền).
 */
public enum PaymentStatus {
    PENDING,
    CONFIRMED,
    REJECTED
}
