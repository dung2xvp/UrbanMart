package com.haui.UrbanMart.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReceiveOrderReturnRequest(
        @Size(max = 500) String note,
        @NotEmpty @Size(max = 100) List<@NotNull @Valid ReceiveOrderReturnItemRequest> items
) {
}
