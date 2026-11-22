package com.haui.UrbanMart.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateStockRequestRequest(
        @NotBlank(message = "Lý do yêu cầu không được để trống")
        @Size(max = 500, message = "Lý do yêu cầu không được vượt quá 500 ký tự")
        String reason,

        @NotEmpty(message = "Yêu cầu phải có ít nhất một sản phẩm")
        @Size(max = 100, message = "Mỗi yêu cầu tối đa 100 sản phẩm")
        List<@NotNull @Valid StockRequestItemWriteRequest> items
) {
}
