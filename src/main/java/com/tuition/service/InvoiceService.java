package com.tuition.service;

import com.tuition.aspect.Auditable;
import com.tuition.dto.InvoiceResponse;
import com.tuition.entity.*;
import com.tuition.exception.BusinessException;
import com.tuition.repository.AttendanceRepository;
import com.tuition.repository.InvoiceDetailRepository;
import com.tuition.repository.InvoiceRepository;
import com.tuition.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceDetailRepository invoiceDetailRepository;
    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;
    private final ArchiveService archiveService;

    /**
     * Tạo hóa đơn cho 1 học sinh theo tháng/năm và giáo viên
     */
    @Transactional
    @Auditable(action = "GENERATE", entityType = "INVOICE")
    public InvoiceResponse generateForStudent(Long studentId, Integer month, Integer year, User currentUser) {
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy học sinh"));

        User teacher = resolveInvoiceTeacher(student, month, year, currentUser);

        // Kiểm tra xem đã có hóa đơn của (học sinh, giáo viên, tháng, năm) này chưa
        Optional<Invoice> existingInvoice = invoiceRepository.findByStudentIdAndTeacherIdAndMonthAndYear(
                studentId, teacher.getId(), month, year);
        if (existingInvoice.isPresent()) {
            throw new BusinessException("Hóa đơn cho học sinh này trong tháng " + month + "/" + year + " đã tồn tại.");
        }

        return createOrUpdateInvoice(student, teacher, month, year, currentUser, new Invoice());
    }

    private User resolveInvoiceTeacher(User student, Integer month, Integer year, User currentUser) {
        if (currentUser.getRole() == Role.TEACHER) {
            return currentUser;
        }
        if (student.getCreatedById() != null) {
            return userRepository.findById(student.getCreatedById())
                    .orElseThrow(() -> new BusinessException("Không tìm thấy giáo viên quản lý học sinh"));
        }
        LocalDate fromDate = LocalDate.of(year, month, 1);
        LocalDate toDate = fromDate.withDayOfMonth(fromDate.lengthOfMonth());
        return attendanceRepository.findByStudentIdAndSessionDateBetween(student.getId(), fromDate, toDate).stream()
                .map(a -> a.getSession().getGroup().getTeacher())
                .findFirst()
                .orElseThrow(() -> new BusinessException("Không xác định được giáo viên cho hóa đơn này"));
    }

    /**
     * Tái tạo lại hóa đơn (Regenerate)
     */
    @Transactional
    @Auditable(action = "REGENERATE", entityType = "INVOICE")
    public InvoiceResponse regenerate(Long invoiceId, User currentUser) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn"));
        checkInvoiceOwnership(invoice, currentUser);

        if (invoice.getInvoiceStatus() == InvoiceDocumentStatus.FINALIZED) {
            throw new BusinessException("Không thể tính lại hóa đơn đã được chốt (FINALIZED).");
        }

        User teacher = invoice.getTeacher() != null
                ? invoice.getTeacher()
                : resolveInvoiceTeacher(invoice.getStudent(), invoice.getMonth(), invoice.getYear(), currentUser);

        // Xóa chi tiết cũ
        invoice.getDetails().clear();
        invoiceDetailRepository.deleteAll(invoiceDetailRepository.findByInvoiceId(invoiceId));

        return createOrUpdateInvoice(invoice.getStudent(), teacher, invoice.getMonth(), invoice.getYear(), currentUser, invoice);
    }

    private InvoiceResponse createOrUpdateInvoice(User student, User teacher, Integer month, Integer year, User currentUser, Invoice invoice) {
        LocalDate fromDate = LocalDate.of(year, month, 1);
        LocalDate toDate = fromDate.withDayOfMonth(fromDate.lengthOfMonth());

        // Lấy tất cả attendance của HS trong tháng, lọc đúng giáo viên & chỉ tính buổi CÓ MẶT (1 = PRESENT)
        List<Attendance> attendances = attendanceRepository.findByStudentIdAndSessionDateBetween(student.getId(), fromDate, toDate);

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<InvoiceDetail> details = new ArrayList<>();

        for (Attendance a : attendances) {
            Session s = a.getSession();
            if (s.getStatus() == SessionStatus.CANCELLED) continue;
            if (!s.getGroup().getTeacher().getId().equals(teacher.getId())) continue;

            // Điểm danh đơn giản: chỉ tính tiền khi có mặt (PRESENT / 1), vắng (ABSENT / 0) không tính tiền
            if (a.getStatus() != AttendanceStatus.PRESENT) continue;

            BigDecimal price = a.getPriceSnapshot() != null ? a.getPriceSnapshot() : BigDecimal.ZERO;
            totalAmount = totalAmount.add(price);

            InvoiceDetail detail = InvoiceDetail.builder()
                    .invoice(invoice)
                    .attendance(a)
                    .course(a.getCourse() != null ? a.getCourse() : s.getGroup().getCourse())
                    .price(price)
                    .sessionDate(s.getDate())
                    .status(a.getStatus())
                    .build();
            details.add(detail);
        }

        if (details.isEmpty()) {
            throw new BusinessException("Học sinh không có buổi học nào có mặt để tính phí trong tháng này.");
        }

        invoice.setStudent(student);
        invoice.setTeacher(teacher);
        invoice.setMonth(month);
        invoice.setYear(year);
        invoice.setTotalSessions(details.size());
        invoice.setTotalAmount(totalAmount);

        if (invoice.getPaidAmount() == null) invoice.setPaidAmount(BigDecimal.ZERO);
        updateInvoiceStatus(invoice);

        invoice.setNeedRegenerate(false);
        invoice.setGeneratedBy(currentUser);
        invoice.setGeneratedAt(java.time.LocalDateTime.now());

        Invoice savedInvoice = invoiceRepository.save(invoice);

        details.forEach(d -> d.setInvoice(savedInvoice));
        invoiceDetailRepository.saveAll(details);
        savedInvoice.setDetails(details);

        return InvoiceResponse.fromEntity(savedInvoice);
    }

    /**
     * Đổi trạng thái hóa đơn thành FINALIZED (có kiểm tra quyền sở hữu)
     */
    @Transactional
    @Auditable(action = "FINALIZE", entityType = "INVOICE")
    public InvoiceResponse finalize(Long invoiceId, User currentUser) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn"));
        checkInvoiceOwnership(invoice, currentUser);
        invoice.setInvoiceStatus(InvoiceDocumentStatus.FINALIZED);
        Invoice saved = invoiceRepository.save(invoice);
        archiveService.snapshotInvoice(saved, "TAX_SNAPSHOT", "Chốt hóa đơn kỳ " + saved.getMonth() + "/" + saved.getYear(), currentUser.getUsername());
        return InvoiceResponse.fromEntity(saved);
    }

    /**
     * Tạo hóa đơn cho tất cả học sinh có điểm danh/học với giáo viên trong tháng
     */
    @Transactional
    public List<InvoiceResponse> generateForTeacher(Long teacherId, Integer month, Integer year, User currentUser) {
        User teacher = userRepository.findById(teacherId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy giáo viên"));
        LocalDate fromDate = LocalDate.of(year, month, 1);
        LocalDate toDate = fromDate.withDayOfMonth(fromDate.lengthOfMonth());

        // Lấy tất cả học sinh thuộc giáo viên (tạo bởi GV hoặc có mặt trong buổi học của GV tháng đó)
        List<User> createdStudents = userRepository.findByRoleAndCreatedById(Role.STUDENT, teacherId);
        List<User> attendedStudents = attendanceRepository.findAll().stream()
                .filter(a -> a.getStatus() == AttendanceStatus.PRESENT
                        && !a.getSession().getDate().isBefore(fromDate)
                        && !a.getSession().getDate().isAfter(toDate)
                        && a.getSession().getGroup().getTeacher().getId().equals(teacherId))
                .map(Attendance::getStudent)
                .toList();

        List<User> allStudents = java.util.stream.Stream.concat(createdStudents.stream(), attendedStudents.stream())
                .distinct()
                .toList();

        List<InvoiceResponse> responses = new ArrayList<>();
        for (User student : allStudents) {
            try {
                if (invoiceRepository.findByStudentIdAndTeacherIdAndMonthAndYear(student.getId(), teacher.getId(), month, year).isEmpty()) {
                    responses.add(createOrUpdateInvoice(student, teacher, month, year, currentUser, new Invoice()));
                }
            } catch (BusinessException e) {
                log.info("Bỏ qua học sinh {}: {}", student.getId(), e.getMessage());
            }
        }
        return responses;
    }

    /**
     * Tạo hóa đơn cho tất cả giáo viên (hoặc 1 giáo viên chỉ định) trong tháng/năm
     */
    @Transactional
    @Auditable(action = "GENERATE_ALL", entityType = "INVOICE")
    public List<InvoiceResponse> generateForAdmin(Long teacherId, Integer month, Integer year, User currentUser) {
        if (teacherId != null) {
            return generateForTeacher(teacherId, month, year, currentUser);
        }
        List<User> teachers = userRepository.findByRole(Role.TEACHER);
        List<InvoiceResponse> all = new ArrayList<>();
        for (User teacher : teachers) {
            all.addAll(generateForTeacher(teacher.getId(), month, year, currentUser));
        }
        return all;
    }

    private void checkInvoiceOwnership(Invoice invoice, User currentUser) {
        if (currentUser.getRole() == Role.TEACHER) {
            Long ownerTeacherId = invoice.getTeacher() != null
                    ? invoice.getTeacher().getId()
                    : invoice.getStudent().getCreatedById();
            if (ownerTeacherId == null || !ownerTeacherId.equals(currentUser.getId())) {
                throw new BusinessException("Bạn không có quyền thao tác trên hóa đơn này");
            }
        }
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getById(Long id, User currentUser) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn"));

        if (currentUser.getRole() == Role.STUDENT && !invoice.getStudent().getId().equals(currentUser.getId())) {
            throw new BusinessException("Bạn không có quyền xem hóa đơn này");
        } else if (currentUser.getRole() == Role.TEACHER) {
            checkInvoiceOwnership(invoice, currentUser);
        }

        return InvoiceResponse.fromEntity(invoice);
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> listByStudent(Long studentId) {
        return invoiceRepository.findByStudentIdOrderByYearDescMonthDesc(studentId).stream()
                .map(InvoiceResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> listAll(Integer month, Integer year, String status) {
        List<Invoice> invoices;
        if (month != null && year != null) {
            invoices = invoiceRepository.findByMonthAndYear(month, year);
        } else {
            invoices = invoiceRepository.findAll();
        }
        
        if (status != null && !status.isEmpty()) {
            InvoiceStatus s = InvoiceStatus.valueOf(status);
            invoices = invoices.stream().filter(i -> i.getStatus() == s).toList();
        }
        
        return invoices.stream().map(InvoiceResponse::fromEntity).toList();
    }
    
    @Transactional(readOnly = true)
    public List<InvoiceResponse> listByTeacher(Long teacherId, Integer month, Integer year, String status) {
        return invoiceRepository.findByTeacherIdAndMonthAndYear(teacherId, month, year).stream()
                .map(InvoiceResponse::fromEntity)
                .toList();
    }

    private void updateInvoiceStatus(Invoice invoice) {
        if (invoice.getPaidAmount().compareTo(BigDecimal.ZERO) == 0) {
            invoice.setStatus(InvoiceStatus.UNPAID);
        } else if (invoice.getPaidAmount().compareTo(invoice.getTotalAmount()) < 0) {
            invoice.setStatus(InvoiceStatus.PARTIAL);
        } else {
            invoice.setStatus(InvoiceStatus.PAID);
        }
    }
}
