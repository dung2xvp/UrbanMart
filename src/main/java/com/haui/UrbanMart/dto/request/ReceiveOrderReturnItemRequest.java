package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReceiveOrderReturnItemRequest(
        @NotNull UUID returnItemId,
        @Min(0) int receivedQuantity,
        @Min(0) int sellableQuantity
) {
}
