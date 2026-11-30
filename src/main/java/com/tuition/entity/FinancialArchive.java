package com.tuition.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Bảng lưu trữ lạnh (Archive / Cold Storage) tách biệt hoàn toàn với bảng nghiệp vụ chính.
 * Dùng để lưu snapshot bất biến cho hóa đơn/thanh toán/bản ghi đã xóa mềm phục vụ đối soát thuế & kiểm toán,
 * tránh làm phình to bảng chính khi hệ thống đạt 10k - 5M users.
 */
@Entity
@Table(
    name = "financial_archives",
    indexes = {
        @Index(name = "idx_fin_arch_entity", columnList = "entity_type, entity_id"),
        @Index(name = "idx_fin_arch_fiscal", columnList = "fiscal_year, fiscal_month"),
        @Index(name = "idx_fin_arch_teacher", columnList = "teacher_id, fiscal_year, fiscal_month"),
        @Index(name = "idx_fin_arch_archived_at", columnList = "archived_at")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FinancialArchive {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity_type", nullable = false, length = 30)
    private String entityType; // INVOICE, PAYMENT, COURSE, GROUP, SESSION, USER

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "fiscal_year")
    private Integer fiscalYear;

    @Column(name = "fiscal_month")
    private Integer fiscalMonth;

    @Column(name = "teacher_id")
    private Long teacherId;

    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "amount_snapshot", precision = 14, scale = 2)
    private BigDecimal amountSnapshot;

    @Column(name = "action", nullable = false, length = 30)
    private String action; // TAX_SNAPSHOT, SOFT_DELETED, ARCHIVED

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String snapshotJson;

    @Column(name = "performed_by", length = 50)
    private String performedBy;

    @Column(name = "archived_at", nullable = false, updatable = false)
    private LocalDateTime archivedAt;

    @PrePersist
    protected void onCreate() {
        if (this.archivedAt == null) {
            this.archivedAt = LocalDateTime.now();
        }
    }
}
