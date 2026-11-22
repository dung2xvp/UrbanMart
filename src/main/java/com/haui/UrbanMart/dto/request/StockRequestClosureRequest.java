package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StockRequestClosureRequest(
        @NotBlank(message = "Lý do đóng yêu cầu không được để trống")
        @Size(max = 500, message = "Lý do đóng yêu cầu không được vượt quá 500 ký tự")
        String note
) {
}
