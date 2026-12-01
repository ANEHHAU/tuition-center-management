package com.tuition.dto;

import com.tuition.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Tên đăng nhập không được để trống")
        @Size(min = 3, max = 50, message = "Tên đăng nhập phải từ 3 đến 50 ký tự")
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "Tên đăng nhập chỉ được chứa chữ cái, số và các ký tự . _ -")
        String username,

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 6, max = 100, message = "Mật khẩu phải từ 6 đến 100 ký tự")
        String password,

        @NotNull(message = "Role không được để trống")
        Role role,

        @NotBlank(message = "Họ và tên không được để trống")
        @Size(max = 100, message = "Họ và tên tối đa 100 ký tự")
        String fullName,

        @Email(message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email tối đa 100 ký tự")
        String email,

        @Pattern(regexp = "^$|^[0-9+\\-()\\s]{3,20}$", message = "Số điện thoại không hợp lệ (3-20 ký tự số)")
        String phone,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự")
        String address,
        @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự")
        String note,
        @Size(max = 255, message = "URL avatar tối đa 255 ký tự")
        String avatarUrl
) {
}
