package com.tuition.service;

import com.tuition.aspect.Auditable;
import com.tuition.dto.PaymentRequest;
import com.tuition.dto.PaymentResponse;
import com.tuition.entity.*;
import com.tuition.exception.BusinessException;
import com.tuition.repository.InvoiceRepository;
import com.tuition.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final ArchiveService archiveService;

    @Transactional
    @Auditable(action = "CREATE", entityType = "PAYMENT")
    public PaymentResponse record(PaymentRequest req, User currentUser) {
        Invoice invoice = invoiceRepository.findById(req.invoiceId())
                .orElseThrow(() -> new BusinessException("Không tìm thấy hóa đơn"));

        checkInvoiceOwnership(invoice, currentUser);

        BigDecimal remaining = invoice.getTotalAmount().subtract(invoice.getPaidAmount());
        if (req.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Số tiền thanh toán phải lớn hơn 0");
        }
        if (req.amount().compareTo(remaining) > 0) {
            throw new BusinessException("Số tiền thanh toán vượt quá số tiền còn nợ (" + remaining + ")");
        }

        Payment payment = Payment.builder()
                .invoice(invoice)
                .amount(req.amount())
                .method(req.method())
                .status(PaymentStatus.CONFIRMED)
                .recordedBy(currentUser)
                .confirmedBy(currentUser)
                .confirmedAt(LocalDateTime.now())
                .note(req.note())
                .build();

        Payment saved = paymentRepository.save(payment);
        applyConfirmedPaymentToInvoice(invoice, req.amount());
        archiveService.snapshotPayment(saved, "TAX_SNAPSHOT", "Ghi nhận thanh toán trực tiếp", currentUser.getUsername());

        return PaymentResponse.fromEntity(saved);
    }

    @Transactional
    @Auditable(action = "CONFIRM", entityType = "PAYMENT")
    public PaymentResponse confirmPayment(Long paymentId, User currentUser) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy giao dịch thanh toán"));
        Invoice invoice = payment.getInvoice();
        checkInvoiceOwnership(invoice, currentUser);

        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BusinessException("Giao dịch này đã được xử lý trước đó");
        }

        BigDecimal remaining = invoice.getTotalAmount().subtract(invoice.getPaidAmount());
        if (payment.getAmount().compareTo(remaining) > 0) {
            throw new BusinessException("Số tiền xác nhận vượt quá số tiền còn nợ (" + remaining + ")");
        }

        payment.setStatus(PaymentStatus.CONFIRMED);
        payment.setConfirmedBy(currentUser);
        payment.setConfirmedAt(LocalDateTime.now());
        Payment saved = paymentRepository.save(payment);

        applyConfirmedPaymentToInvoice(invoice, payment.getAmount());
        archiveService.snapshotPayment(saved, "TAX_SNAPSHOT", "Xác nhận thanh toán học sinh gửi", currentUser.getUsername());
        return PaymentResponse.fromEntity(saved);
    }

    @Transactional
    @Auditable(action = "REJECT", entityType = "PAYMENT")
    public PaymentResponse rejectPayment(Long paymentId, String reason, User currentUser) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException("Không tìm thấy giao dịch thanh toán"));
        Invoice invoice = payment.getInvoice();
        checkInvoiceOwnership(invoice, currentUser);

        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BusinessException("Giao dịch này đã được xử lý trước đó");
        }

        payment.setStatus(PaymentStatus.REJECTED);
        payment.setConfirmedBy(currentUser);
        payment.setConfirmedAt(LocalDateTime.now());
        if (reason != null && !reason.isBlank()) {
            payment.setNote((payment.getNote() != null ? payment.getNote() + " | " : "") + "[TỪ CHỐI]: " + reason);
        }
        Payment saved = paymentRepository.save(payment);
        archiveService.snapshotPayment(saved, "REJECTED_SNAPSHOT", reason, currentUser.getUsername());
        return PaymentResponse.fromEntity(saved);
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

    private void applyConfirmedPaymentToInvoice(Invoice invoice, BigDecimal amount) {
        invoice.setPaidAmount(invoice.getPaidAmount().add(amount));
        if (invoice.getPaidAmount().compareTo(invoice.getTotalAmount()) >= 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        } else {
            invoice.setStatus(InvoiceStatus.PARTIAL);
        }
        invoiceRepository.save(invoice);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listByInvoice(Long invoiceId) {
        return paymentRepository.findByInvoiceId(invoiceId).stream()
                .map(PaymentResponse::fromEntity)
                .toList();
    }
}
