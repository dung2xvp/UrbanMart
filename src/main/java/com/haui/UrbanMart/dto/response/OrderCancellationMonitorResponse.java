package com.haui.UrbanMart.dto.response;

public record OrderCancellationMonitorResponse(
        String month,
        int warningThreshold,
        PageResponse<CustomerCancellationMonitorResponse> flaggedCustomers
) {
}
