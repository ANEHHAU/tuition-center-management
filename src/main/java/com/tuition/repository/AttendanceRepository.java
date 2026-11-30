package com.tuition.repository;

import com.tuition.entity.Attendance;
import com.tuition.entity.AttendanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    List<Attendance> findBySessionId(Long sessionId);

    Optional<Attendance> findBySessionIdAndStudentId(Long sessionId, Long studentId);

    List<Attendance> findByStudentIdAndSessionDateBetween(Long studentId, LocalDate from, LocalDate to);

    @Query(value = "SELECT a FROM Attendance a " +
            "JOIN FETCH a.session s " +
            "JOIN FETCH s.group g " +
            "JOIN FETCH g.course c " +
            "JOIN FETCH c.teacher " +
            "WHERE a.student.id = :studentId " +
            "AND s.date BETWEEN :from AND :to " +
            "AND (:courseId IS NULL OR c.id = :courseId) " +
            "AND (:status IS NULL OR a.status = :status) " +
            "ORDER BY s.date DESC",
           countQuery = "SELECT COUNT(a) FROM Attendance a " +
            "JOIN a.session s " +
            "JOIN s.group g " +
            "WHERE a.student.id = :studentId " +
            "AND s.date BETWEEN :from AND :to " +
            "AND (:courseId IS NULL OR g.course.id = :courseId) " +
            "AND (:status IS NULL OR a.status = :status)")
    Page<Attendance> findStudentHistoryPaged(@Param("studentId") Long studentId,
                                             @Param("from") LocalDate from,
                                             @Param("to") LocalDate to,
                                             @Param("courseId") Long courseId,
                                             @Param("status") AttendanceStatus status,
                                             Pageable pageable);

    long countByStudentIdAndStatusAndSessionDateBetween(Long studentId, AttendanceStatus status,
                                                        LocalDate from, LocalDate to);

    void deleteBySessionId(Long sessionId);

    long countBySessionId(Long sessionId);
}
