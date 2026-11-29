package com.haui.UrbanMart.dto.request;

import lombok.Data;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

@Data
public class VnpayRequest {
    @NotNull
    private UUID orderId;
}
