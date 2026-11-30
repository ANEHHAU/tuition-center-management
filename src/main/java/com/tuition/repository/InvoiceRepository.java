package com.tuition.repository;

import com.tuition.entity.Invoice;
import com.tuition.entity.InvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByStudentIdAndMonthAndYear(Long studentId, Integer month, Integer year);

    Optional<Invoice> findByStudentIdAndTeacherIdAndMonthAndYear(Long studentId, Long teacherId, Integer month, Integer year);

    List<Invoice> findByStudentIdOrderByYearDescMonthDesc(Long studentId);

    List<Invoice> findByMonthAndYear(Integer month, Integer year);

    @Query("SELECT i FROM Invoice i WHERE (i.teacher.id = :teacherId OR (i.teacher IS NULL AND i.student.createdById = :teacherId)) AND i.month = :month AND i.year = :year")
    List<Invoice> findByTeacherIdAndMonthAndYear(@Param("teacherId") Long teacherId, @Param("month") Integer month, @Param("year") Integer year);

    // Danh sách nợ (JOIN FETCH student để tránh N+1 query)
    @Query("SELECT i FROM Invoice i JOIN FETCH i.student WHERE i.status IN :statuses")
    List<Invoice> findByStatusIn(@Param("statuses") List<InvoiceStatus> statuses);

    @Query("SELECT i FROM Invoice i JOIN FETCH i.student WHERE (i.teacher.id = :teacherId OR (i.teacher IS NULL AND i.student.createdById = :teacherId)) AND i.status IN :statuses")
    List<Invoice> findByTeacherIdAndStatusIn(@Param("teacherId") Long teacherId, @Param("statuses") List<InvoiceStatus> statuses);

    @Query("SELECT i.student.id, i.student.fullName, SUM(i.totalAmount - i.paidAmount), MIN(i.year * 100 + i.month), COUNT(i) " +
           "FROM Invoice i " +
           "WHERE (:teacherId IS NULL OR i.teacher.id = :teacherId OR (i.teacher IS NULL AND i.student.createdById = :teacherId)) " +
           "AND i.status IN :statuses " +
           "GROUP BY i.student.id, i.student.fullName " +
           "ORDER BY SUM(i.totalAmount - i.paidAmount) DESC")
    List<Object[]> aggregateDebtReport(@Param("teacherId") Long teacherId, @Param("statuses") List<InvoiceStatus> statuses);
}
