package com.tuition.controller;

import com.tuition.dto.CourseRequest;
import com.tuition.dto.CourseResponse;
import com.tuition.entity.User;
import com.tuition.repository.UserRepository;
import com.tuition.service.CourseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/courses")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminCourseController {

    private final CourseService courseService;
    private final UserRepository userRepository;

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
    }

    @GetMapping
    public List<CourseResponse> getAllCourses(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserDetails userDetails) {
        List<CourseResponse> list = courseService.listByCurrentUser(getCurrentUser(userDetails));
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.toLowerCase().trim();
            list = list.stream()
                    .filter(c -> (c.name() != null && c.name().toLowerCase().contains(kw))
                            || (c.teacherName() != null && c.teacherName().toLowerCase().contains(kw)))
                    .toList();
        }
        if (status != null && !status.isBlank()) {
            list = list.stream()
                    .filter(c -> c.status() != null && c.status().name().equalsIgnoreCase(status.trim()))
                    .toList();
        }
        return list;
    }

    @GetMapping("/{id}")
    public CourseResponse getCourse(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        return courseService.getById(id, getCurrentUser(userDetails));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse createCourse(@RequestBody @Valid CourseRequest req, @AuthenticationPrincipal UserDetails userDetails) {
        return courseService.create(req, getCurrentUser(userDetails));
    }

    @PutMapping("/{id}")
    public CourseResponse updateCourse(@PathVariable Long id, @RequestBody @Valid CourseRequest req, @AuthenticationPrincipal UserDetails userDetails) {
        return courseService.update(id, req, getCurrentUser(userDetails));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourse(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        courseService.delete(id, getCurrentUser(userDetails));
    }
}
