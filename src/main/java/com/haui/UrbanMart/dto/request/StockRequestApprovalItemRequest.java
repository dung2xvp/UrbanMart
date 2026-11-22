package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

public record StockRequestApprovalItemRequest(
        @NotNull(message = "Dòng yêu cầu không được để trống")
        UUID itemId,

        @NotNull(message = "Số lượng duyệt không được để trống")
        @PositiveOrZero(message = "Số lượng duyệt không được âm")
        Integer approvedQuantity
) {
}
