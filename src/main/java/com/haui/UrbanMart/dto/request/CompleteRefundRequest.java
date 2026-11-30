package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompleteRefundRequest(
        @NotBlank @Size(max = 150) String refundReference
) {
}
