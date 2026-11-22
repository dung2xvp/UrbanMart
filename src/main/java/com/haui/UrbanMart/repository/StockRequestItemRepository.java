package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.StockRequestItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StockRequestItemRepository extends JpaRepository<StockRequestItem, UUID> {

    @EntityGraph(attributePaths = {"product"})
    List<StockRequestItem> findAllByStockRequest_Id(UUID stockRequestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"product", "stockRequest", "stockRequest.branch"})
    @Query("""
            SELECT item
            FROM StockRequestItem item
            WHERE item.id = :itemId
              AND item.stockRequest.id = :requestId
            """)
    Optional<StockRequestItem> findForUpdateByIdAndRequestId(
            @Param("itemId") UUID itemId,
            @Param("requestId") UUID requestId
    );
}
