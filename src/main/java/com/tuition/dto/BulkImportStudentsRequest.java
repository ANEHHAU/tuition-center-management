package com.tuition.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * DTO nhận danh sách học sinh từ Excel/Google Sheet để tạo nhanh tài khoản.
 */
public record BulkImportStudentsRequest(
        @NotEmpty(message = "Danh sách học sinh không được để trống")
        @Valid
        List<StudentRow> students,

        String defaultPassword,

        boolean randomPassword,

        Long groupId
) {
    public record StudentRow(
            @NotBlank(message = "Họ và tên không được để trống")
            String fullName,
            String username,
            String email,
            String phone,
            String address,
            String note
    ) {
    }
}
