package com.tuition.dto;

import com.tuition.entity.SessionStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record SessionRequest(
        @NotNull(message = "Mã nhóm không được để trống")
        Long groupId,

        @NotNull(message = "Ngày học không được để trống")
        LocalDate date,

        @NotNull(message = "Giờ bắt đầu không được để trống")
        LocalTime startTime,

        @NotNull(message = "Giờ kết thúc không được để trống")
        LocalTime endTime,

        @Size(max = 100, message = "Tên phòng tối đa 100 ký tự")
        String room,

        SessionStatus status,

        @Size(max = 2000, message = "Ghi chú buổi học tối đa 2000 ký tự")
        String note
) {
}
