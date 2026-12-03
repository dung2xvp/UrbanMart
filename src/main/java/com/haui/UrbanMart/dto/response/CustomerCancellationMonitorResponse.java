package com.haui.UrbanMart.dto.response;

import java.util.List;
import java.util.UUID;

public record CustomerCancellationMonitorResponse(
        UUID customerId,
        String customerName,
        String customerPhone,
        long cancellationCount,
        long codCancellationCount,
        List<OrderCancellationHistoryResponse> cancellations
) {
}
