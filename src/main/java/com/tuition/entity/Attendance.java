package com.tuition.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Entity đại diện cho bản ghi điểm danh của 1 học sinh trong 1 buổi học.
 * price_snapshot: chốt giá tại thời điểm điểm danh để không bị ảnh hưởng khi sửa giá course sau này.
 */
@Entity
@Table(
    name = "attendances",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = {"session_id", "student_id"})
    },
    indexes = {
        @Index(name = "idx_att_student_present", columnList = "student_id, is_present"),
        @Index(name = "idx_att_group_course", columnList = "group_id, course_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private Session session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private Group group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttendanceStatus status;

    /**
     * Lưu đơn giản dạng 1 (true = Có mặt) / 0 (false = Vắng) để query tính tiền cực nhanh.
     */
    @Column(name = "is_present", nullable = false)
    @Builder.Default
    private Boolean isPresent = true;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "price_snapshot", precision = 12, scale = 2)
    private BigDecimal priceSnapshot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private User recordedBy;

    @Column(name = "recorded_at")
    private LocalDateTime recordedAt;

    @PrePersist
    @PreUpdate
    protected void syncFields() {
        if (this.status != null) {
            this.isPresent = (this.status == AttendanceStatus.PRESENT);
        } else if (this.isPresent != null) {
            this.status = this.isPresent ? AttendanceStatus.PRESENT : AttendanceStatus.ABSENT;
        }
        if (this.session != null) {
            if (this.group == null) this.group = this.session.getGroup();
            if (this.course == null && this.session.getGroup() != null) {
                this.course = this.session.getGroup().getCourse();
            }
        }
    }
}
