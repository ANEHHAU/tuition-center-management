package com.tuition.dto;

import com.tuition.entity.Enrollment;
import com.tuition.entity.EnrollmentStatus;

import java.time.LocalDate;

public record EnrollmentResponse(
        Long id,
        Long studentId,
        String studentName,
        String studentEmail,
        String studentPhone,
        Long groupId,
        String groupName,
        LocalDate joinDate,
        LocalDate leaveDate,
        EnrollmentStatus status
) {
    public static EnrollmentResponse fromEntity(Enrollment enrollment) {
        return new EnrollmentResponse(
                enrollment.getId(),
                enrollment.getStudent().getId(),
                enrollment.getStudent().getFullName(),
                enrollment.getStudent().getEmail(),
                enrollment.getStudent().getPhone(),
                enrollment.getGroup().getId(),
                enrollment.getGroup().getName(),
                enrollment.getJoinDate(),
                enrollment.getLeaveDate(),
                enrollment.getStatus()
        );
    }
}
