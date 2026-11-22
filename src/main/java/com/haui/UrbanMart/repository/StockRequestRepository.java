package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.StockRequest;
import com.haui.UrbanMart.entity.StockRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface StockRequestRepository extends JpaRepository<StockRequest, UUID> {

    @EntityGraph(attributePaths = {"branch", "requestedBy", "reviewedBy"})
    Page<StockRequest> findAllByBranch_Id(UUID branchId, Pageable pageable);

    @EntityGraph(attributePaths = {"branch", "requestedBy", "reviewedBy"})
    @Query("""
            SELECT request
            FROM StockRequest request
            WHERE (:status IS NULL OR request.status = :status)
            """)
    Page<StockRequest> findAllForAdmin(
            @Param("status") StockRequestStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"branch", "requestedBy", "reviewedBy"})
    Optional<StockRequest> findByIdAndBranch_Id(UUID id, UUID branchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT request
            FROM StockRequest request
            WHERE request.id = :requestId
            """)
    Optional<StockRequest> findForUpdateById(@Param("requestId") UUID requestId);
}
