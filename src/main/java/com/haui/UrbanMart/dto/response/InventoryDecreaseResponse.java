package com.haui.UrbanMart.dto.response;

import com.haui.UrbanMart.entity.InventoryMovement;

import java.time.OffsetDateTime;
import java.util.UUID;

public record InventoryDecreaseResponse(
        UUID movementId,
        UUID branchId,
        String branchName,
        UUID productId,
        String productSku,
        String productName,
        String productUnit,
        int quantityReduced,
        String reason,
        UUID performedById,
        String performedByName,
        OffsetDateTime createdAt
) {
    public static InventoryDecreaseResponse from(InventoryMovement movement) {
        return new InventoryDecreaseResponse(
                movement.getId(),
                movement.getBranch().getId(),
                movement.getBranch().getName(),
                movement.getProduct().getId(),
                movement.getProduct().getSku(),
                movement.getProduct().getName(),
                movement.getProduct().getUnit(),
                Math.negateExact(movement.getOnHandDelta()),
                movement.getReason(),
                movement.getPerformedBy() == null ? null : movement.getPerformedBy().getId(),
                movement.getPerformedBy() == null
                        ? null
                        : movement.getPerformedBy().getFullName(),
                movement.getCreatedAt()
        );
    }
}
