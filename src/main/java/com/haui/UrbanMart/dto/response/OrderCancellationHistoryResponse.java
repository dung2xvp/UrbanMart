package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record OrderCancellationHistoryResponse(
        UUID orderId,
        String orderCode,
        PaymentMethod paymentMethod,
        BigDecimal totalAmount,
        String reason,
        OffsetDateTime cancelledAt
) {
}
