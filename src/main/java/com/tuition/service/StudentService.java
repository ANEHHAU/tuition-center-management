package com.tuition.service;

import com.tuition.dto.*;
import com.tuition.entity.*;
import com.tuition.exception.BusinessException;
import com.tuition.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final CourseRepository courseRepository;
    private final GroupRepository groupRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SessionRepository sessionRepository;
    private final AttendanceRepository attendanceRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardStats(User student) {
        Long studentId = student.getId();
        
        List<Enrollment> enrollments = enrollmentRepository.findByStudentIdAndStatus(studentId, EnrollmentStatus.ACTIVE);
        long totalGroups = enrollments.size();
        long totalCourses = enrollments.stream().map(e -> e.getGroup().getCourse().getId()).distinct().count();
        
        long totalSessionsAttended = attendanceRepository.countByStudentIdAndStatusAndSessionDateBetween(
                studentId, AttendanceStatus.PRESENT, LocalDate.of(2000, 1, 1), LocalDate.of(2100, 1, 1)
        );

        List<Invoice> invoices = invoiceRepository.findByStudentIdOrderByYearDescMonthDesc(studentId);
        BigDecimal currentDebt = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.UNPAID || i.getStatus() == InvoiceStatus.PARTIAL)
                .map(i -> i.getTotalAmount().subtract(i.getPaidAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
                
        long unreadInvoices = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.UNPAID) // Simple heuristic
                .count();

        return Map.of(
                "totalCourses", totalCourses,
                "totalGroups", totalGroups,
                "totalSessionsAttended", totalSessionsAttended,
                "currentDebt", currentDebt,
                "unreadInvoices", unreadInvoices
        );
    }

    @Transactional(readOnly = true)
    public List<StudentSessionResponse> getUpcomingSessions(User student, int days) {
        LocalDate today = LocalDate.now();
        LocalDate to = today.plusDays(days);
        return getSessionsByRange(student, today, to);
    }
    
    @Transactional(readOnly = true)
    public List<StudentSessionResponse> getTodaySessions(User student) {
        LocalDate today = LocalDate.now();
        return getSessionsByRange(student, today, today);
    }

    @Transactional(readOnly = true)
    public List<StudentSessionResponse> getSessionsByRange(User student, LocalDate from, LocalDate to) {
        List<Enrollment> enrollments = enrollmentRepository.findByStudentIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE);
        List<Session> allSessions = new ArrayList<>();
        
        for (Enrollment e : enrollments) {
            List<Session> sessions = sessionRepository.findByGroupIdAndDateBetween(e.getGroup().getId(), from, to);
            allSessions.addAll(sessions);
        }
        
        allSessions.sort(Comparator.comparing(Session::getDate).thenComparing(Session::getStartTime));
        
        return allSessions.stream().map(StudentSessionResponse::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public StudentSessionResponse getSessionDetail(User student, Long sessionId) {
        Session session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy buổi học"));

        boolean isEnrolled = enrollmentRepository
                .findByStudentIdAndGroupIdAndStatus(student.getId(), session.getGroup().getId(), EnrollmentStatus.ACTIVE)
                .isPresent();
        Optional<Attendance> attendanceOpt = attendanceRepository.findBySessionIdAndStudentId(sessionId, student.getId());
        if (!isEnrolled && attendanceOpt.isEmpty()) {
            throw new BusinessException("Bạn không có quyền xem buổi học này");
        }

        StudentSessionResponse resp = StudentSessionResponse.fromEntity(session);

        // Attach student's attendance
        attendanceOpt.ifPresent(att -> {
            resp.setMyAttendanceStatus(att.getStatus());
            resp.setMyAttendanceNote(att.getNote());
        });

        return resp;
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentSessionResponse> searchSchedule(User student, LocalDate from, LocalDate to, Long courseId, BaseSearchRequest request) {
        List<StudentSessionResponse> all = getSessionsByRange(student, 
                from != null ? from : LocalDate.now().minusMonths(1), 
                to != null ? to : LocalDate.now().plusMonths(1));
                
        if (courseId != null) {
            all = all.stream().filter(s -> Objects.equals(s.getCourseId(), courseId)).toList();
        }
        
        // Paginate manually with safe bounds
        int page = request.getSafePage();
        int size = request.getSafeSize();
        int start = page * size;
        int end = Math.min((start + size), all.size());
        List<StudentSessionResponse> pageContent = start <= end && start < all.size() ? all.subList(start, end) : Collections.emptyList();
        
        return PageResponse.of(new PageImpl<>(pageContent, PageRequest.of(page, size), all.size()));
    }

    @Transactional(readOnly = true)
    public PageResponse<CourseResponse> getMyCourses(User student, BaseSearchRequest request) {
        List<Enrollment> enrollments = enrollmentRepository.findByStudentIdAndStatus(student.getId(), EnrollmentStatus.ACTIVE);
        List<Course> courses = enrollments.stream().map(e -> e.getGroup().getCourse()).distinct().toList();
        
        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            String kw = request.getKeyword().toLowerCase().trim();
            courses = courses.stream()
                    .filter(c -> c.getName().toLowerCase().contains(kw) || (c.getTeacher() != null && c.getTeacher().getFullName().toLowerCase().contains(kw)))
                    .toList();
        }
        
        int page = request.getSafePage();
        int size = request.getSafeSize();
        int start = page * size;
        int end = Math.min((start + size), courses.size());
        List<Course> pageContent = start <= end && start < courses.size() ? courses.subList(start, end) : Collections.emptyList();
        
        List<CourseResponse> responses = pageContent.stream()
                .map(c -> CourseResponse.fromEntity(c, groupRepository.countByCourseId(c.getId())))
                .toList();
                
        return PageResponse.of(new PageImpl<>(responses, PageRequest.of(page, size), courses.size()));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAttendanceStats(User student, LocalDate from, LocalDate to) {
        long present = attendanceRepository.countByStudentIdAndStatusAndSessionDateBetween(
                student.getId(), AttendanceStatus.PRESENT, from, to);
        long absent = attendanceRepository.countByStudentIdAndStatusAndSessionDateBetween(
                student.getId(), AttendanceStatus.ABSENT, from, to);
        long total = present + absent;

        double rate = total == 0 ? 0 : (double) present / total * 100;
        return Map.of(
                "present", present,
                "absent", absent,
                "excused", 0L,
                "total", total,
                "rate", Math.round(rate * 10.0) / 10.0
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentAttendanceResponse> getAttendanceHistory(User student, LocalDate from, LocalDate to, Long courseId, AttendanceStatus status, BaseSearchRequest request) {
        Pageable pageable = PageRequest.of(request.getSafePage(), request.getSafeSize());
        Page<Attendance> page = attendanceRepository.findStudentHistoryPaged(
                student.getId(), from, to, courseId, status, pageable);
        return PageResponse.of(page.map(StudentAttendanceResponse::fromEntity));
    }
    
    @Transactional
    public void notifyPayment(User student, Long invoiceId, Map<String, Object> payload) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn"));

        if (!invoice.getStudent().getId().equals(student.getId())) {
            throw new BusinessException("Hóa đơn không thuộc về bạn");
        }

        if (payload == null || payload.get("amount") == null) {
            throw new BusinessException("Vui lòng nhập số tiền thanh toán");
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(payload.get("amount").toString());
        } catch (NumberFormatException e) {
            throw new BusinessException("Số tiền thanh toán không hợp lệ");
        }

        BigDecimal remaining = invoice.getTotalAmount().subtract(invoice.getPaidAmount());
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Số tiền thanh toán phải lớn hơn 0");
        }
        if (amount.compareTo(remaining) > 0) {
            throw new BusinessException("Số tiền thanh toán vượt quá số tiền còn nợ (" + remaining + ")");
        }

        String methodStr = payload.get("method") != null ? payload.get("method").toString() : "BANK_TRANSFER";
        String note = payload.getOrDefault("note", "").toString();

        PaymentMethod method;
        try {
            method = PaymentMethod.valueOf(methodStr);
        } catch (Exception e) {
            method = PaymentMethod.BANK_TRANSFER;
        }

        // Chỉ tạo yêu cầu thanh toán ở trạng thái PENDING, tuyệt đối không tự cộng vào paidAmount
        String finalNote = "[HS BÁO CK - CHỜ XÁC NHẬN] " + note;

        Payment payment = Payment.builder()
                .invoice(invoice)
                .amount(amount)
                .method(method)
                .status(PaymentStatus.PENDING)
                .paidAt(java.time.LocalDateTime.now())
                .recordedBy(student)
                .note(finalNote)
                .build();

        paymentRepository.save(payment);
    }
}
