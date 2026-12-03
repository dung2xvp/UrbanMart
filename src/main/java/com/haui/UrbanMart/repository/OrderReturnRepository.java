package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.OrderReturn;
import com.haui.UrbanMart.entity.OrderReturnStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderReturnRepository extends JpaRepository<OrderReturn, UUID> {

    @EntityGraph(attributePaths = {"order", "customer", "reviewedBy", "refundedBy"})
    List<OrderReturn> findAllByCustomer_IdAndOrder_IdOrderByCreatedAtDesc(
            UUID customerId,
            UUID orderId
    );

    @EntityGraph(attributePaths = {"order", "customer", "reviewedBy", "refundedBy"})
    @Query("""
            SELECT returnRow
            FROM OrderReturn returnRow
            WHERE (:status IS NULL OR returnRow.status = :status)
            """)
    Page<OrderReturn> findAllForAdmin(
            @Param("status") OrderReturnStatus status,
            Pageable pageable
    );

    List<OrderReturn> findAllByOrder_IdAndStatus(
            UUID orderId,
            OrderReturnStatus status
    );

    @EntityGraph(attributePaths = {"order", "customer", "reviewedBy", "refundedBy"})
    Optional<OrderReturn> findById(UUID id);

    @EntityGraph(attributePaths = {"order", "customer", "reviewedBy", "refundedBy"})
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT returnRow
            FROM OrderReturn returnRow
            WHERE returnRow.id = :returnId
            """)
    Optional<OrderReturn> findForUpdateById(@Param("returnId") UUID returnId);
}
