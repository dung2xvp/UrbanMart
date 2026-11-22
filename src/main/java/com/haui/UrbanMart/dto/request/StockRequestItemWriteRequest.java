package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record StockRequestItemWriteRequest(
        @NotNull(message = "Sản phẩm không được để trống")
        UUID productId,

        @NotNull(message = "Số lượng yêu cầu không được để trống")
        @Positive(message = "Số lượng yêu cầu phải lớn hơn 0")
        Integer quantity
) {
}
