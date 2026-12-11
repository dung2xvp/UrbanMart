package com.haui.UrbanMart.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ChatSessionSummaryResponse(
        String sessionId,
        UUID branchId,
        String title,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
