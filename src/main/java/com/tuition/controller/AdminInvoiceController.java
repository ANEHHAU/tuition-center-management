package com.tuition.controller;

import com.tuition.dto.*;
import com.tuition.entity.User;
import com.tuition.repository.UserRepository;
import com.tuition.service.InvoiceService;
import com.tuition.service.PaymentService;
import com.tuition.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin/invoices")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminInvoiceController {

    private final InvoiceService invoiceService;
    private final PaymentService paymentService;
    private final ReportService reportService;
    private final UserRepository userRepository;

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
    }

    @GetMapping
    public List<InvoiceResponse> getInvoices(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) String keyword) {
        List<InvoiceResponse> list = invoiceService.listAll(month, year, status);
        if (studentId != null) {
            list = list.stream().filter(i -> studentId.equals(i.studentId())).toList();
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.toLowerCase().trim();
            list = list.stream()
                    .filter(i -> (i.studentName() != null && i.studentName().toLowerCase().contains(kw))
                            || (i.teacherName() != null && i.teacherName().toLowerCase().contains(kw)))
                    .toList();
        }
        return list;
    }

    @GetMapping("/{id}")
    public InvoiceResponse getInvoiceDetail(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return invoiceService.getById(id, getCurrentUser(userDetails));
    }

    @GetMapping("/{id}/payments")
    public List<PaymentResponse> getInvoicePayments(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        invoiceService.getById(id, getCurrentUser(userDetails));
        return paymentService.listByInvoice(id);
    }

    @PostMapping("/generate")
    public List<InvoiceResponse> generateInvoices(
            @RequestBody @Valid GenerateInvoiceRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return invoiceService.generateForAdmin(req.teacherId(), req.month(), req.year(), getCurrentUser(userDetails));
    }

    @PostMapping("/{id}/finalize")
    public InvoiceResponse finalizeInvoice(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return invoiceService.finalize(id, getCurrentUser(userDetails));
    }

    @PostMapping("/payments/{paymentId}/confirm")
    public PaymentResponse confirmPayment(@PathVariable Long paymentId, @AuthenticationPrincipal UserDetails userDetails) {
        return paymentService.confirmPayment(paymentId, getCurrentUser(userDetails));
    }

    @PostMapping("/payments/{paymentId}/reject")
    public PaymentResponse rejectPayment(
            @PathVariable Long paymentId,
            @RequestBody(required = false) java.util.Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        String reason = body != null ? body.get("reason") : null;
        return paymentService.rejectPayment(paymentId, reason, getCurrentUser(userDetails));
    }

    @PostMapping("/{id}/regenerate")
    public InvoiceResponse regenerateInvoice(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return invoiceService.regenerate(id, getCurrentUser(userDetails));
    }

    @PostMapping("/payments")
    public PaymentResponse recordPayment(
            @RequestBody @Valid PaymentRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        return paymentService.record(req, getCurrentUser(userDetails));
    }

    @GetMapping("/reports/revenue")
    public RevenueReportResponse getRevenueReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return reportService.revenueByTeacher(null, from, to);
    }

    @GetMapping("/reports/debt")
    public List<DebtReportResponse> getDebtReport() {
        return reportService.debtReport(null);
    }
}
