package com.tuition.repository;

import com.tuition.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByInvoiceId(Long invoiceId);

    // Báo cáo doanh thu toàn hệ thống trong khoảng thời gian (chỉ tính payment đã CONFIRMED)
    @Query("SELECT SUM(p.amount) FROM Payment p WHERE p.status = com.tuition.entity.PaymentStatus.CONFIRMED AND p.paidAt >= :from AND p.paidAt <= :to")
    BigDecimal sumAmountByPaidAtBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // Báo cáo doanh thu của riêng giáo viên (chỉ tính payment đã CONFIRMED)
    @Query("SELECT SUM(p.amount) FROM Payment p WHERE p.status = com.tuition.entity.PaymentStatus.CONFIRMED AND (p.invoice.teacher.id = :teacherId OR (p.invoice.teacher IS NULL AND p.invoice.student.createdById = :teacherId)) AND p.paidAt >= :from AND p.paidAt <= :to")
    BigDecimal sumAmountByTeacherAndPaidAtBetween(@Param("teacherId") Long teacherId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
