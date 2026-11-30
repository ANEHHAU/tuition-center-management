package com.tuition.service;

import com.tuition.dto.DebtReportResponse;
import com.tuition.dto.RevenueReportResponse;
import com.tuition.entity.Invoice;
import com.tuition.entity.InvoiceStatus;
import com.tuition.entity.User;
import com.tuition.repository.InvoiceRepository;
import com.tuition.repository.PaymentRepository;
import com.tuition.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public RevenueReportResponse revenueByTeacher(Long teacherId, LocalDateTime from, LocalDateTime to) {
        BigDecimal total;
        List<RevenueReportResponse.TeacherRevenue> teacherRevenues = new ArrayList<>();
        
        if (teacherId == null) {
            total = paymentRepository.sumAmountByPaidAtBetween(from, to);
        } else {
            total = paymentRepository.sumAmountByTeacherAndPaidAtBetween(teacherId, from, to);
            User teacher = userRepository.findById(teacherId).orElseThrow();
            teacherRevenues.add(new RevenueReportResponse.TeacherRevenue(teacherId, teacher.getFullName(), total != null ? total : BigDecimal.ZERO));
        }
        
        if (total == null) total = BigDecimal.ZERO;
        
        return new RevenueReportResponse(from, to, total, teacherRevenues);
    }

    @Transactional(readOnly = true)
    public List<DebtReportResponse> debtReport(Long teacherId) {
        List<InvoiceStatus> debtStatuses = List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIAL, InvoiceStatus.OVERDUE);
        List<Object[]> rows = invoiceRepository.aggregateDebtReport(teacherId, debtStatuses);

        List<DebtReportResponse> report = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Long studentId = (Long) row[0];
            String fullName = (String) row[1];
            BigDecimal totalDebt = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
            Integer ym = row[3] != null ? ((Number) row[3]).intValue() : null;
            int invoiceCount = row[4] != null ? ((Number) row[4]).intValue() : 0;

            String oldestMonthStr = ym != null ? (ym % 100) + "/" + (ym / 100) : "";
            report.add(new DebtReportResponse(studentId, fullName, totalDebt, oldestMonthStr, invoiceCount));
        }

        return report;
    }
}
