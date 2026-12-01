package com.tuition.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tuition.dto.PageResponse;
import com.tuition.entity.FinancialArchive;
import com.tuition.entity.Invoice;
import com.tuition.entity.Payment;
import com.tuition.repository.FinancialArchiveRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArchiveService {

    private final FinancialArchiveRepository archiveRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void recordSnapshot(String entityType,
                               Long entityId,
                               Integer fiscalYear,
                               Integer fiscalMonth,
                               Long teacherId,
                               Long studentId,
                               BigDecimal amountSnapshot,
                               String action,
                               String reason,
                               Map<String, Object> payload,
                               String performedBy) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            FinancialArchive archive = FinancialArchive.builder()
                    .entityType(entityType)
                    .entityId(entityId)
                    .fiscalYear(fiscalYear)
                    .fiscalMonth(fiscalMonth)
                    .teacherId(teacherId)
                    .studentId(studentId)
                    .amountSnapshot(amountSnapshot)
                    .action(action)
                    .reason(reason)
                    .snapshotJson(json)
                    .performedBy(performedBy != null ? performedBy : "SYSTEM")
                    .build();
            archiveRepository.save(archive);
        } catch (Exception e) {
            log.warn("Failed to record financial archive for {} #{}: {}", entityType, entityId, e.getMessage());
        }
    }

    @Transactional
    public void snapshotInvoice(Invoice invoice, String action, String reason, String performedBy) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("invoiceId", invoice.getId());
        data.put("studentId", invoice.getStudent().getId());
        data.put("studentName", invoice.getStudent().getFullName());
        data.put("teacherId", invoice.getTeacher() != null ? invoice.getTeacher().getId() : null);
        data.put("month", invoice.getMonth());
        data.put("year", invoice.getYear());
        data.put("totalAmount", invoice.getTotalAmount());
        data.put("paidAmount", invoice.getPaidAmount());
        data.put("status", invoice.getStatus().name());
        data.put("invoiceStatus", invoice.getInvoiceStatus().name());

        recordSnapshot(
                "INVOICE",
                invoice.getId(),
                invoice.getYear(),
                invoice.getMonth(),
                invoice.getTeacher() != null ? invoice.getTeacher().getId() : null,
                invoice.getStudent().getId(),
                invoice.getTotalAmount(),
                action,
                reason,
                data,
                performedBy
        );
    }

    @Transactional
    public void snapshotPayment(Payment payment, String action, String reason, String performedBy) {
        Invoice inv = payment.getInvoice();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("paymentId", payment.getId());
        data.put("invoiceId", inv.getId());
        data.put("amount", payment.getAmount());
        data.put("method", payment.getMethod() != null ? payment.getMethod().name() : null);
        data.put("status", payment.getStatus() != null ? payment.getStatus().name() : null);
        data.put("paidAt", payment.getPaidAt() != null ? payment.getPaidAt().toString() : null);
        data.put("note", payment.getNote());

        recordSnapshot(
                "PAYMENT",
                payment.getId(),
                inv.getYear(),
                inv.getMonth(),
                inv.getTeacher() != null ? inv.getTeacher().getId() : null,
                inv.getStudent() != null ? inv.getStudent().getId() : null,
                payment.getAmount(),
                action,
                reason,
                data,
                performedBy
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<FinancialArchive> searchArchives(String entityType, Integer fiscalYear, Integer fiscalMonth, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<FinancialArchive> result = archiveRepository.search(entityType, fiscalYear, fiscalMonth, PageRequest.of(safePage, safeSize));
        return PageResponse.of(result);
    }
}
