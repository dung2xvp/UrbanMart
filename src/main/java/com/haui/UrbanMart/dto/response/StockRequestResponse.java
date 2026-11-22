package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.entity.StockRequestStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record StockRequestResponse(
        UUID id,
        UUID branchId,
        String branchName,
        UUID requestedById,
        String requestedByName,
        StockRequestStatus status,
        String reason,
        String adminNote,
        UUID reviewedById,
        String reviewedByName,
        OffsetDateTime reviewedAt,
        String closeNote,
        UUID closedById,
        String closedByName,
        OffsetDateTime closedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<Item> items
) {
    public record Item(
            UUID id,
            UUID productId,
            String productSku,
            String productName,
            String unit,
            int requestedQuantity,
            int approvedQuantity,
            int receivedQuantity,
            int remainingQuantity
    ) {
    }
}
