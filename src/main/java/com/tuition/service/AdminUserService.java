package com.tuition.service;

import com.tuition.aspect.Auditable;
import com.tuition.dto.BaseSearchRequest;
import com.tuition.dto.PageResponse;
import com.tuition.dto.RegisterRequest;
import com.tuition.dto.UpdateUserRequest;
import com.tuition.dto.UserResponse;
import com.tuition.entity.Role;
import com.tuition.entity.User;
import com.tuition.entity.UserStatus;
import com.tuition.exception.BusinessException;
import com.tuition.repository.UserRepository;
import com.tuition.repository.spec.UserSpecification;
import com.tuition.util.SortUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;

    /**
     * Lấy danh sách người dùng, hỗ trợ Search 3-in-1, Filter, Pagination, và Sắp xếp tiếng Việt
     */
    public PageResponse<UserResponse> searchUsers(BaseSearchRequest req, Role role, UserStatus status) {
        Specification<User> spec = Specification.where(UserSpecification.searchKeyword(req.getKeyword()));

        if (role != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("role"), role));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }

        // Sắp xếp và phân trang trực tiếp trên DB để đảm bảo hiệu năng với 10k - 5M users
        Sort.Direction dir = "asc".equalsIgnoreCase(req.getSortDir()) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String rawSortBy = req.getSortBy() != null && !req.getSortBy().isEmpty() ? req.getSortBy() : "id";
        String sortBy = "name".equalsIgnoreCase(rawSortBy) ? "fullName" : rawSortBy;
        Pageable pageable = PageRequest.of(req.getSafePage(), req.getSafeSize(), Sort.by(dir, sortBy));

        Page<User> page = userRepository.findAll(spec, pageable);
        return PageResponse.of(page.map(UserResponse::fromEntity));
    }

    public UserResponse getUserById(Long id) {
        return UserResponse.fromEntity(userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy người dùng")));
    }

    @Transactional
    @Auditable(action = "CREATE", entityType = "USER")
    public UserResponse createUser(RegisterRequest req) {
        return authService.createByAdmin(req);
    }

    @Transactional
    @Auditable(action = "UPDATE", entityType = "USER")
    public UserResponse updateUser(Long id, UpdateUserRequest req) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy người dùng"));

        if (req.email() != null && !req.email().isBlank() && !req.email().equalsIgnoreCase(user.getEmail())) {
            if (userRepository.existsByEmail(req.email())) {
                throw new BusinessException("Email đã được sử dụng");
            }
            user.setEmail(req.email());
        }

        if (req.fullName() != null) user.setFullName(req.fullName());
        if (req.phone() != null) user.setPhone(req.phone());
        if (req.address() != null) user.setAddress(req.address());
        if (req.note() != null) user.setNote(req.note());
        if (req.avatarUrl() != null) user.setAvatarUrl(req.avatarUrl());
        
        // Update UserRequest from user is not having role? Let's add role to it or just don't update role for now if not present.
        return UserResponse.fromEntity(userRepository.save(user));
    }
    
    // Phương thức có thêm tham số Role (khóa cứng không cho đổi sang/từ ADMIN)
    @Transactional
    @Auditable(action = "UPDATE_ROLE", entityType = "USER")
    public UserResponse updateRole(Long id, Role role) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy người dùng"));
        if (user.getRole() == Role.ADMIN || role == Role.ADMIN) {
            throw new BusinessException("Hệ thống chỉ có duy nhất 1 tài khoản ADMIN, không thể thay đổi quyền ADMIN");
        }
        user.setRole(role);
        return UserResponse.fromEntity(userRepository.save(user));
    }

    @Transactional
    @Auditable(action = "DELETE", entityType = "USER")
    public void softDelete(Long id, String currentUsername) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy người dùng"));

        if (user.getUsername().equals(currentUsername)) {
            throw new BusinessException("Bạn không thể tự xóa chính mình");
        }

        if (user.getRole() == Role.ADMIN) {
            throw new BusinessException("Tài khoản ADMIN duy nhất là vĩnh viễn ACTIVE, không thể xóa");
        }

        user.setStatus(UserStatus.INACTIVE);
        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        userRepository.save(user);
    }

    @Transactional
    @Auditable(action = "UPDATE_STATUS", entityType = "USER")
    public UserResponse changeStatus(Long id, UserStatus status, String currentUsername) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy người dùng"));

        if (user.getUsername().equals(currentUsername) && status == UserStatus.INACTIVE) {
            throw new BusinessException("Bạn không thể tự khóa tài khoản của mình");
        }

        if (user.getRole() == Role.ADMIN && status == UserStatus.INACTIVE) {
            throw new BusinessException("Tài khoản ADMIN duy nhất là vĩnh viễn ACTIVE, không thể khóa");
        }

        user.setStatus(status);
        if (status == UserStatus.INACTIVE) {
            user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        }
        return UserResponse.fromEntity(userRepository.save(user));
    }

    @Transactional
    @Auditable(action = "RESET_PASSWORD", entityType = "USER")
    public void resetPassword(Long id, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new BusinessException("Mật khẩu mới phải chứa ít nhất 6 ký tự");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Không tìm thấy người dùng"));
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        userRepository.save(user);
    }

    @Transactional
    @Auditable(action = "BULK_IMPORT", entityType = "USER")
    public com.tuition.dto.BulkImportStudentsResponse bulkImportStudents(com.tuition.dto.BulkImportStudentsRequest req) {
        String fallbackPassword = (req.defaultPassword() != null && !req.defaultPassword().isBlank())
                ? req.defaultPassword()
                : "123456";
        java.security.SecureRandom secureRandom = new java.security.SecureRandom();
        List<com.tuition.dto.BulkImportStudentsResponse.CreatedAccountInfo> created = new java.util.ArrayList<>();
        List<String> errors = new java.util.ArrayList<>();
        int rowIdx = 0;

        for (com.tuition.dto.BulkImportStudentsRequest.StudentRow row : req.students()) {
            rowIdx++;
            try {
                String username = (row.username() != null && !row.username().isBlank())
                        ? row.username().trim()
                        : generateUniqueUsername(row.fullName(), secureRandom);

                if (userRepository.existsByUsername(username)) {
                    errors.add("Dòng " + rowIdx + ": Username '" + username + "' đã tồn tại");
                    continue;
                }
                if (row.email() != null && !row.email().isBlank() && userRepository.existsByEmail(row.email().trim())) {
                    errors.add("Dòng " + rowIdx + ": Email '" + row.email() + "' đã tồn tại");
                    continue;
                }

                String rawPassword = req.randomPassword() ? generateRandomPassword(secureRandom, 8) : fallbackPassword;
                User student = User.builder()
                        .username(username)
                        .password(passwordEncoder.encode(rawPassword))
                        .fullName(row.fullName().trim())
                        .email(row.email() != null && !row.email().isBlank() ? row.email().trim() : null)
                        .phone(row.phone() != null && !row.phone().isBlank() ? row.phone().trim() : null)
                        .address(row.address())
                        .note(row.note())
                        .role(Role.STUDENT)
                        .status(UserStatus.ACTIVE)
                        .build();

                User saved = userRepository.save(student);
                created.add(new com.tuition.dto.BulkImportStudentsResponse.CreatedAccountInfo(
                        saved.getId(), username, saved.getFullName(), rawPassword, saved.getEmail(), saved.getPhone()
                ));
            } catch (Exception e) {
                errors.add("Dòng " + rowIdx + ": " + e.getMessage());
            }
        }
        return new com.tuition.dto.BulkImportStudentsResponse(req.students().size(), created.size(), errors.size(), created, errors);
    }

    private String generateUniqueUsername(String fullName, java.security.SecureRandom random) {
        String normalized = java.text.Normalizer.normalize(fullName == null ? "hs" : fullName, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-zA-Z0-9]", "")
                .toLowerCase();
        if (normalized.isEmpty()) normalized = "hs";
        if (normalized.length() > 12) normalized = normalized.substring(0, 12);
        String candidate = normalized + (1000 + random.nextInt(9000));
        while (userRepository.existsByUsername(candidate)) {
            candidate = normalized + (1000 + random.nextInt(9000));
        }
        return candidate;
    }

    private String generateRandomPassword(java.security.SecureRandom random, int length) {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
