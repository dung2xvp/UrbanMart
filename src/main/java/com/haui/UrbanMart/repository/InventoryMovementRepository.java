package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.InventoryMovement;
import com.haui.UrbanMart.entity.InventoryMovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface InventoryMovementRepository
        extends JpaRepository<InventoryMovement, UUID> {

    @EntityGraph(attributePaths = {"branch", "product", "performedBy"})
    @Query("""
            select movement
            from InventoryMovement movement
            where movement.movementType = :movementType
              and movement.onHandDelta < 0
              and (:branchId is null or movement.branch.id = :branchId)
              and (:productId is null or movement.product.id = :productId)
              and (:reason is null or movement.reason = :reason)
              and (:startTime is null or movement.createdAt >= :startTime)
              and (:endTime is null or movement.createdAt <= :endTime)
            """)
    Page<InventoryMovement> findDecreases(
            @Param("movementType") InventoryMovementType movementType,
            @Param("branchId") UUID branchId,
            @Param("productId") UUID productId,
            @Param("reason") String reason,
            @Param("startTime") OffsetDateTime startTime,
            @Param("endTime") OffsetDateTime endTime,
            Pageable pageable
    );

    List<InventoryMovement> findAllByOrder_IdOrderByCreatedAtAsc(UUID orderId);
}
