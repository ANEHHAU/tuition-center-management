package com.tuition.controller;

import com.tuition.dto.SessionRequest;
import com.tuition.dto.SessionResponse;
import com.tuition.entity.User;
import com.tuition.repository.UserRepository;
import com.tuition.service.SessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Controller quản lý buổi học cho Admin
 */
@RestController
@RequestMapping("/api/admin/sessions")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSessionController {

    private final SessionService sessionService;
    private final UserRepository userRepository;

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
    }

    @GetMapping
    public List<SessionResponse> getSessions(
            @RequestParam(required = false) Long groupId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = getCurrentUser(userDetails);
        List<SessionResponse> list;
        if (groupId == null) {
            list = sessionService.listAll(currentUser, from, to);
        } else if (from != null && to != null) {
            list = sessionService.listByRange(groupId, from, to, currentUser);
        } else {
            list = sessionService.listByGroup(groupId, currentUser);
        }
        if (status != null && !status.isBlank()) {
            list = list.stream()
                    .filter(s -> s.status() != null && s.status().name().equalsIgnoreCase(status.trim()))
                    .toList();
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.toLowerCase().trim();
            list = list.stream()
                    .filter(s -> (s.groupName() != null && s.groupName().toLowerCase().contains(kw))
                            || (s.courseName() != null && s.courseName().toLowerCase().contains(kw))
                            || (s.room() != null && s.room().toLowerCase().contains(kw)))
                    .toList();
        }
        return list;
    }

    @GetMapping("/{id}")
    public SessionResponse getSession(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return sessionService.getById(id, getCurrentUser(userDetails));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse createSession(@RequestBody @Valid SessionRequest req, @AuthenticationPrincipal UserDetails userDetails) {
        return sessionService.create(req, getCurrentUser(userDetails));
    }

    @PutMapping("/{id}")
    public SessionResponse updateSession(@PathVariable Long id, @RequestBody @Valid SessionRequest req, @AuthenticationPrincipal UserDetails userDetails) {
        return sessionService.update(id, req, getCurrentUser(userDetails));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSession(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        sessionService.delete(id, getCurrentUser(userDetails));
    }

    @PostMapping("/{id}/cancel")
    public SessionResponse cancelSession(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return sessionService.cancel(id, getCurrentUser(userDetails));
    }
}
