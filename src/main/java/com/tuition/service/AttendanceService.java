package com.tuition.service;

import com.tuition.dto.AttendanceItemRequest;
import com.tuition.dto.AttendanceResponse;
import com.tuition.entity.*;
import com.tuition.exception.BusinessException;
import com.tuition.repository.AttendanceRepository;
import com.tuition.repository.EnrollmentRepository;
import com.tuition.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Service quản lý điểm danh (Attendance).
 * Chỉ HS có Enrollment active TẠI THỜI ĐIỂM session.date mới được điểm danh.
 */
@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SessionService sessionService;
    private final UserRepository userRepository;
    private final com.tuition.repository.InvoiceRepository invoiceRepository;
    private final com.tuition.repository.TeacherStudentRepository teacherStudentRepository;

    /**
     * Lấy danh sách HS cần điểm danh cho 1 session.
     * Tách khỏi ràng buộc cứng joinDate/leaveDate, đồng thời bỏ N+1 query bằng 1 query findBySessionId.
     */
    @Transactional(readOnly = true)
    public AttendanceResponse getStudentsToAttend(Long sessionId) {
        Session session = sessionService.getSessionOrThrow(sessionId);
        Long groupId = session.getGroup().getId();

        List<Enrollment> activeEnrollments = enrollmentRepository.findByGroupIdAndStatus(groupId, EnrollmentStatus.ACTIVE);
        java.util.Map<Long, Attendance> existingMap = attendanceRepository.findBySessionId(sessionId).stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.getStudent().getId(), a -> a, (a, b) -> a));

        List<AttendanceResponse.AttendanceItem> items = new ArrayList<>();
        for (Enrollment enrollment : activeEnrollments) {
            User student = enrollment.getStudent();
            Attendance existing = existingMap.get(student.getId());
            items.add(new AttendanceResponse.AttendanceItem(
                    student.getId(),
                    student.getFullName(),
                    existing != null ? existing.getStatus() : null,
                    existing != null ? existing.getNote() : null,
                    existing != null ? existing.getRecordedAt() : null,
                    existing != null ? existing.getPriceSnapshot() : null
            ));
        }

        return new AttendanceResponse(sessionId, items);
    }

    /**
     * Lưu/cập nhật điểm danh (chỉ PRESENT / ABSENT = 1 / 0) cho 1 session.
     */
    @Transactional
    public AttendanceResponse saveAttendance(Long sessionId, List<AttendanceItemRequest> items, User currentUser) {
        Session session = sessionService.getSessionOrThrow(sessionId);
        Group group = session.getGroup();
        Course course = group.getCourse();
        User teacher = group.getTeacher();

        if (currentUser.getRole() != Role.ADMIN
                && !teacher.getId().equals(currentUser.getId())) {
            throw new BusinessException("Bạn không có quyền điểm danh cho buổi học này");
        }

        BigDecimal priceSnapshot = course.getPricePerSession();
        java.util.Map<Long, Attendance> existingMap = attendanceRepository.findBySessionId(sessionId).stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.getStudent().getId(), a -> a, (a, b) -> a));

        List<AttendanceResponse.AttendanceItem> responseItems = new ArrayList<>();

        for (AttendanceItemRequest item : items) {
            User student = userRepository.findById(item.studentId())
                    .orElseThrow(() -> new BusinessException("Không tìm thấy học sinh với id: " + item.studentId()));

            boolean isBannedByTeacher = teacherStudentRepository
                    .existsByTeacherIdAndStudentIdAndStatus(teacher.getId(), student.getId(), UserStatus.INACTIVE);
            if (isBannedByTeacher) {
                throw new BusinessException("Học sinh " + student.getFullName() + " đang bị khóa (INACTIVE) bởi giáo viên");
            }

            Attendance attendance = existingMap.getOrDefault(item.studentId(), Attendance.builder()
                    .session(session)
                    .group(group)
                    .course(course)
                    .student(student)
                    .priceSnapshot(priceSnapshot)
                    .build());

            attendance.setGroup(group);
            attendance.setCourse(course);
            attendance.setStatus(item.status());
            attendance.setIsPresent(item.status() == AttendanceStatus.PRESENT);
            attendance.setNote(item.note());
            attendance.setRecordedBy(currentUser);
            attendance.setRecordedAt(LocalDateTime.now());

            if (attendance.getId() == null) {
                attendance.setPriceSnapshot(priceSnapshot);
            }

            Attendance saved = attendanceRepository.save(attendance);

            invoiceRepository.findByStudentIdAndTeacherIdAndMonthAndYear(
                    student.getId(),
                    teacher.getId(),
                    session.getDate().getMonthValue(),
                    session.getDate().getYear()
            ).ifPresent(invoice -> {
                if (invoice.getInvoiceStatus() == com.tuition.entity.InvoiceDocumentStatus.FINALIZED) {
                    throw new BusinessException("Hóa đơn của học sinh " + student.getFullName() + " trong tháng này đã chốt, không thể điểm danh lại.");
                }
                invoice.setNeedRegenerate(true);
                invoiceRepository.save(invoice);
            });

            responseItems.add(new AttendanceResponse.AttendanceItem(
                    student.getId(),
                    student.getFullName(),
                    saved.getStatus(),
                    saved.getNote(),
                    saved.getRecordedAt(),
                    saved.getPriceSnapshot()
            ));
        }

        if (session.getStatus() == SessionStatus.SCHEDULED) {
            session.setStatus(SessionStatus.COMPLETED);
        }

        return new AttendanceResponse(sessionId, responseItems);
    }

    /**
     * Lấy lịch sử điểm danh theo session
     */
    @Transactional(readOnly = true)
    public AttendanceResponse getBySession(Long sessionId) {
        List<Attendance> attendances = attendanceRepository.findBySessionId(sessionId);
        List<AttendanceResponse.AttendanceItem> items = attendances.stream()
                .map(a -> new AttendanceResponse.AttendanceItem(
                        a.getStudent().getId(),
                        a.getStudent().getFullName(),
                        a.getStatus(),
                        a.getNote(),
                        a.getRecordedAt(),
                        a.getPriceSnapshot()
                ))
                .toList();
        return new AttendanceResponse(sessionId, items);
    }

    /**
     * HS xem lịch sử điểm danh của mình trong khoảng thời gian
     */
    @Transactional(readOnly = true)
    public List<AttendanceResponse.AttendanceItem> getByStudent(Long studentId, LocalDate from, LocalDate to) {
        return attendanceRepository.findByStudentIdAndSessionDateBetween(studentId, from, to).stream()
                .map(a -> new AttendanceResponse.AttendanceItem(
                        a.getStudent().getId(),
                        a.getStudent().getFullName(),
                        a.getStatus(),
                        a.getNote(),
                        a.getRecordedAt(),
                        a.getPriceSnapshot()
                ))
                .toList();
    }
}
