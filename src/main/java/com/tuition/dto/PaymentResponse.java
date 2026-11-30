package com.tuition.dto;

import com.tuition.entity.Payment;
import com.tuition.entity.PaymentMethod;
import com.tuition.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long invoiceId,
        BigDecimal amount,
        PaymentMethod method,
        PaymentStatus status,
        LocalDateTime paidAt,
        String recordedByName,
        String confirmedByName,
        LocalDateTime confirmedAt,
        String note
) {
    public static PaymentResponse fromEntity(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getInvoice().getId(),
                payment.getAmount(),
                payment.getMethod(),
                payment.getStatus(),
                payment.getPaidAt(),
                payment.getRecordedBy() != null ? payment.getRecordedBy().getFullName() : null,
                payment.getConfirmedBy() != null ? payment.getConfirmedBy().getFullName() : null,
                payment.getConfirmedAt(),
                payment.getNote()
        );
    }
}
