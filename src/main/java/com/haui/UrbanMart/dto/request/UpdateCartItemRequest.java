package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class UpdateCartItemRequest {
    @Min(1)
    private int quantity;

    private UUID branchId;
}
