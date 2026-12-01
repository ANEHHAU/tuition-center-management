package com.tuition.controller;

import com.tuition.dto.AttendanceItemRequest;
import com.tuition.dto.AttendanceRequest;
import com.tuition.dto.AttendanceResponse;
import com.tuition.entity.*;
import com.tuition.exception.BusinessException;
import com.tuition.repository.AttendanceRepository;
import com.tuition.repository.EnrollmentRepository;
import com.tuition.repository.UserRepository;
import com.tuition.service.AttendanceService;
import com.tuition.service.SessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/attendance")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminAttendanceController {

    private final AttendanceService attendanceService;
    private final AttendanceRepository attendanceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SessionService sessionService;
    private final UserRepository userRepository;

    public record AdminAttendanceItem(
            Long id,
            Long studentId,
            String studentName,
            String studentEmail,
            AttendanceStatus status,
            BigDecimal priceSnapshot,
            String note
    ) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<AdminAttendanceItem> getAttendance(@RequestParam Long sessionId) {
        Session session = sessionService.getSessionOrThrow(sessionId);
        Long groupId = session.getGroup().getId();
        BigDecimal defaultPrice = session.getGroup().getCourse() != null
                ? session.getGroup().getCourse().getPricePerSession()
                : BigDecimal.ZERO;

        List<Enrollment> activeEnrollments = enrollmentRepository.findByGroupIdAndStatus(groupId, EnrollmentStatus.ACTIVE);
        Map<Long, Attendance> existingMap = attendanceRepository.findBySessionId(sessionId).stream()
                .collect(Collectors.toMap(a -> a.getStudent().getId(), a -> a, (a, b) -> a));

        List<AdminAttendanceItem> items = new ArrayList<>();
        for (Enrollment enrollment : activeEnrollments) {
            User student = enrollment.getStudent();
            Attendance existing = existingMap.get(student.getId());
            items.add(new AdminAttendanceItem(
                    existing != null ? existing.getId() : null,
                    student.getId(),
                    student.getFullName(),
                    student.getEmail(),
                    existing != null ? existing.getStatus() : AttendanceStatus.PRESENT,
                    existing != null && existing.getPriceSnapshot() != null ? existing.getPriceSnapshot() : defaultPrice,
                    existing != null ? existing.getNote() : ""
            ));
        }
        return items;
    }

    @PostMapping
    public AttendanceResponse saveAttendance(
            @RequestParam Long sessionId,
            @RequestBody @Valid AttendanceRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        User admin = userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
        return attendanceService.saveAttendance(sessionId, req.items(), admin);
    }

    @PutMapping("/{id}")
    public AttendanceResponse updateSingleAttendance(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy bản ghi điểm danh"));
        User admin = userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
        AttendanceStatus status = AttendanceStatus.valueOf(body.get("status"));
        String note = body.get("note");
        return attendanceService.saveAttendance(
                attendance.getSession().getId(),
                List.of(new AttendanceItemRequest(attendance.getStudent().getId(), status, note)),
                admin
        );
    }
}
