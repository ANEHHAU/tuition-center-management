package com.tuition.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Bảng quan hệ Giáo viên - Học sinh.
 * Cho phép 1 học sinh học với nhiều giáo viên, và mỗi giáo viên có quyền đặt trạng thái
 * ACTIVE / INACTIVE độc lập cho học sinh đó mà không ảnh hưởng tới giáo viên khác.
 */
@Entity
@Table(
    name = "teacher_students",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = {"teacher_id", "student_id"})
    },
    indexes = {
        @Index(name = "idx_ts_teacher_status", columnList = "teacher_id, status"),
        @Index(name = "idx_ts_student_status", columnList = "student_id, status")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TeacherStudent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", nullable = false)
    private User teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private UserStatus status = UserStatus.ACTIVE;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = UserStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
