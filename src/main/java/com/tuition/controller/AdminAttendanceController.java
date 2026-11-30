package com.tuition.controller;

import com.tuition.dto.AttendanceRequest;
import com.tuition.dto.AttendanceResponse;
import com.tuition.entity.User;
import com.tuition.repository.UserRepository;
import com.tuition.service.AttendanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/attendance")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminAttendanceController {

    private final AttendanceService attendanceService;
    private final UserRepository userRepository;

    @GetMapping
    public AttendanceResponse getAttendance(@RequestParam Long sessionId) {
        return attendanceService.getStudentsToAttend(sessionId);
    }

    @PostMapping
    public AttendanceResponse saveAttendance(
            @RequestParam Long sessionId,
            @RequestBody @Valid AttendanceRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        User admin = userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
        return attendanceService.saveAttendance(sessionId, req.items(), admin);
    }
}
