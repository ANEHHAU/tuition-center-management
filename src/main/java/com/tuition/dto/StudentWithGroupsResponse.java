package com.tuition.dto;

import com.tuition.entity.User;
import com.tuition.entity.UserStatus;

import java.util.List;

public record StudentWithGroupsResponse(
        Long id,
        String username,
        String fullName,
        String email,
        String phone,
        UserStatus status,
        List<String> enrolledGroups
) {
    public static StudentWithGroupsResponse fromEntity(User user, List<String> groups) {
        return fromEntity(user, user.getStatus(), groups);
    }

    public static StudentWithGroupsResponse fromEntity(User user, UserStatus effectiveStatus, List<String> groups) {
        return new StudentWithGroupsResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                effectiveStatus != null ? effectiveStatus : user.getStatus(),
                groups
        );
    }
}
