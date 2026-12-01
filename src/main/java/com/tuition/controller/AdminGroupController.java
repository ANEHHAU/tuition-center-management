package com.tuition.controller;

import com.tuition.dto.EnrollmentRequest;
import com.tuition.dto.EnrollmentResponse;
import com.tuition.dto.GroupRequest;
import com.tuition.dto.GroupResponse;
import com.tuition.entity.User;
import com.tuition.repository.UserRepository;
import com.tuition.service.GroupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/groups")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminGroupController {

    private final GroupService groupService;
    private final UserRepository userRepository;

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
    }

    @GetMapping
    public List<GroupResponse> getAllGroups(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserDetails userDetails) {
        List<GroupResponse> list = (courseId != null)
                ? groupService.listByCourse(courseId, getCurrentUser(userDetails))
                : groupService.listByCurrentTeacher(getCurrentUser(userDetails));
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.toLowerCase().trim();
            list = list.stream()
                    .filter(g -> (g.name() != null && g.name().toLowerCase().contains(kw))
                            || (g.courseName() != null && g.courseName().toLowerCase().contains(kw))
                            || (g.teacherName() != null && g.teacherName().toLowerCase().contains(kw)))
                    .toList();
        }
        if (status != null && !status.isBlank()) {
            list = list.stream()
                    .filter(g -> g.status() != null && g.status().name().equalsIgnoreCase(status.trim()))
                    .toList();
        }
        return list;
    }

    @GetMapping("/{id}")
    public GroupResponse getGroup(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return groupService.getById(id, getCurrentUser(userDetails));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse createGroup(@RequestBody @Valid GroupRequest req, @AuthenticationPrincipal UserDetails userDetails) {
        return groupService.create(req, getCurrentUser(userDetails));
    }

    @PutMapping("/{id}")
    public GroupResponse updateGroup(@PathVariable Long id, @RequestBody @Valid GroupRequest req, @AuthenticationPrincipal UserDetails userDetails) {
        return groupService.update(id, req, getCurrentUser(userDetails));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGroup(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        groupService.delete(id, getCurrentUser(userDetails));
    }

    // ========= Quản lý học sinh trong nhóm =========

    @GetMapping("/{groupId}/students")
    public List<EnrollmentResponse> getStudentsInGroup(@PathVariable Long groupId, @AuthenticationPrincipal UserDetails userDetails) {
        return groupService.getStudentsInGroup(groupId, getCurrentUser(userDetails));
    }

    @PostMapping("/{groupId}/students")
    public EnrollmentResponse addStudent(@PathVariable Long groupId, @RequestBody @Valid EnrollmentRequest req, @AuthenticationPrincipal UserDetails userDetails) {
        return groupService.addStudent(groupId, req.studentId(), req.joinDate(), getCurrentUser(userDetails));
    }

    @DeleteMapping("/{groupId}/students/{studentId}")
    public EnrollmentResponse removeStudent(@PathVariable Long groupId, @PathVariable Long studentId, @RequestParam(required = false) LocalDate leaveDate, @AuthenticationPrincipal UserDetails userDetails) {
        return groupService.removeStudent(groupId, studentId, leaveDate, getCurrentUser(userDetails));
    }

    // ========= Public Link (giống teacher) =========

    @PostMapping("/{groupId}/public-link/regenerate")
    public java.util.Map<String, String> regeneratePublicLink(@PathVariable Long groupId, @AuthenticationPrincipal UserDetails userDetails) {
        String token = groupService.regeneratePublicLink(groupId, getCurrentUser(userDetails));
        return java.util.Map.of("url", "/public/schedule/" + token, "token", token);
    }

    @PutMapping("/{groupId}/public-link/revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokePublicLink(@PathVariable Long groupId, @AuthenticationPrincipal UserDetails userDetails) {
        groupService.revokePublicLink(groupId, getCurrentUser(userDetails));
    }

    @GetMapping("/{groupId}/public-link")
    public java.util.Map<String, String> getPublicLink(@PathVariable Long groupId, @AuthenticationPrincipal UserDetails userDetails) {
        String url = groupService.getPublicLink(groupId, getCurrentUser(userDetails));
        return java.util.Map.of("url", url);
    }
}
