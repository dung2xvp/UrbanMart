package com.haui.UrbanMart.dto.request;

import jakarta.validation.constraints.Size;

public record CompleteOrderReturnRefundRequest(
        @Size(max = 150) String refundReference
) {
}
