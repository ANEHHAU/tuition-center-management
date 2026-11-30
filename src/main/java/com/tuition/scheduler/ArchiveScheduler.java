package com.tuition.scheduler;

import com.tuition.entity.Invoice;
import com.tuition.entity.InvoiceStatus;
import com.tuition.repository.InvoiceRepository;
import com.tuition.service.ArchiveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Tác vụ định kỳ tách dữ liệu cũ sang kho lưu trữ lạnh (financial_archives)
 * phục vụ đối soát thuế/kế toán và giữ bảng chính gọn nhẹ.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ArchiveScheduler {

    private final InvoiceRepository invoiceRepository;
    private final ArchiveService archiveService;

    /**
     * Chạy vào 02:00 sáng ngày 01 hàng tháng:
     * Ghi nhận snapshot lưu trữ lạnh cho các hóa đơn đã thanh toán (PAID) cũ hơn 12 tháng.
     */
    @Scheduled(cron = "0 0 2 1 * *")
    @Transactional
    public void archiveOldPaidInvoices() {
        LocalDate cutoff = LocalDate.now().minusMonths(12);
        int cutoffYm = cutoff.getYear() * 100 + cutoff.getMonthValue();

        List<Invoice> paidInvoices = invoiceRepository.findByStatusIn(List.of(InvoiceStatus.PAID));
        int count = 0;
        for (Invoice inv : paidInvoices) {
            int ym = inv.getYear() * 100 + inv.getMonth();
            if (ym <= cutoffYm && inv.getDeletedAt() == null) {
                archiveService.snapshotInvoice(
                        inv,
                        "MONTHLY_COLD_ARCHIVE",
                        "Lưu trữ định kỳ hóa đơn PAID quá 12 tháng",
                        "SYSTEM_SCHEDULER"
                );
                count++;
            }
        }
        if (count > 0) {
            log.info("ArchiveScheduler: Đã tạo cold-archive snapshot cho {} hóa đơn cũ.", count);
        }
    }
}
