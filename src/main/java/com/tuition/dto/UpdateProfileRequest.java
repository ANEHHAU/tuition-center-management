package com.tuition.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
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
