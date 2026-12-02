package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateOrderReturnItemRequest(
        @NotNull UUID orderItemId,
        @Min(1) int quantity
) {
}
