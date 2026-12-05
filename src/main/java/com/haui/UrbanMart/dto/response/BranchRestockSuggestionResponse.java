package com.haui.UrbanMart.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record BranchRestockSuggestionResponse(
        UUID branchId,
        OffsetDateTime generatedAt,
        int salesWindowDays,
        int targetCoverageDays,
        List<Suggestion> suggestions
) {
    public record Suggestion(
            UUID productId,
            String productName,
            String sku,
            String unit,
            long soldLast30Days,
            BigDecimal averageDailySales,
            int stockQuantity,
            int reservedQuantity,
            int expiredQuantity,
            int availableStock,
            int inboundApprovedQuantity,
            int minStockLevel,
            int targetStock,
            int suggestedQuantity,
            Confidence confidence,
            int aiRank,
            String reason
    ) {
    }

    public enum Confidence {
        LOW,
        MEDIUM
    }
}
