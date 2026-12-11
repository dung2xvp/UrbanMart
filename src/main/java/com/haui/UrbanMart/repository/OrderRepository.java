package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.Order;
import com.haui.UrbanMart.entity.OrderActor;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    @EntityGraph(attributePaths = {"branch"})
    Page<Order> findAllByCustomer_IdOrderByCreatedAtDesc(
            UUID customerId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"branch"})
    Page<Order> findAllByCustomer_IdAndStatusInOrderByCreatedAtDesc(
            UUID customerId,
            Set<OrderStatus> statuses,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"branch"})
    Optional<Order> findByIdAndCustomer_Id(UUID orderId, UUID customerId);

    @EntityGraph(attributePaths = {"branch"})
    Optional<Order> findByOrderCodeIgnoreCaseAndCustomer_Id(String orderCode, UUID customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT orderRow
            FROM Order orderRow
            WHERE orderRow.id = :orderId
              AND orderRow.customer.id = :customerId
            """)
    Optional<Order> findForReturnByIdAndCustomerId(
            @Param("orderId") UUID orderId,
            @Param("customerId") UUID customerId
    );

    Optional<Order> findByCustomer_IdAndClientRequestId(
            UUID customerId,
            UUID clientRequestId
    );

    boolean existsByCustomer_IdAndStatus(UUID customerId, OrderStatus status);

    boolean existsByBranch_IdAndStatusIn(UUID branchId, Set<OrderStatus> statuses);

    @EntityGraph(attributePaths = {"branch"})
    Optional<Order> findByIdAndBranch_Id(UUID orderId, UUID branchId);

    @EntityGraph(attributePaths = {"branch"})
    Page<Order> findAllByBranch_IdOrderByCreatedAtDesc(
            UUID branchId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"branch"})
    Page<Order> findAllByBranch_IdAndStatusOrderByCreatedAtDesc(
            UUID branchId,
            OrderStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"branch"})
    @Query(
            value = """
                    SELECT o
                    FROM Order o
                    WHERE o.branch.id = :branchId
                      AND (CAST(:status AS string) IS NULL OR o.status = :status)
                      AND (CAST(:fromDate AS timestamp) IS NULL OR o.createdAt >= :fromDate)
                      AND (CAST(:toDateExclusive AS timestamp) IS NULL OR o.createdAt < :toDateExclusive)
                    """,
            countQuery = """
                    SELECT COUNT(o)
                    FROM Order o
                    WHERE o.branch.id = :branchId
                      AND (CAST(:status AS string) IS NULL OR o.status = :status)
                      AND (CAST(:fromDate AS timestamp) IS NULL OR o.createdAt >= :fromDate)
                      AND (CAST(:toDateExclusive AS timestamp) IS NULL OR o.createdAt < :toDateExclusive)
                    """
    )
    Page<Order> findBranchOrders(
            @Param("branchId") UUID branchId,
            @Param("status") OrderStatus status,
            @Param("fromDate") OffsetDateTime fromDate,
            @Param("toDateExclusive") OffsetDateTime toDateExclusive,
            Pageable pageable
    );

    Page<Order> findAllByStatusAndPaymentStatusAndRefundRequiredTrueOrderByCancelledAtAsc(
            OrderStatus status,
            PaymentStatus paymentStatus,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT u.id AS "customerId",
                           u.full_name AS "customerName",
                           u.phone AS "customerPhone",
                           COUNT(o.id) AS "cancellationCount",
                           SUM(CASE WHEN o.payment_method = 'COD' THEN 1 ELSE 0 END)
                               AS "codCancellationCount"
                    FROM orders o
                    JOIN users u ON u.id = o.customer_id
                    WHERE o.status = 'CANCELLED'
                      AND o.cancelled_by = 'CUSTOMER'
                      AND o.cancelled_at >= :start
                      AND o.cancelled_at < :end
                    GROUP BY u.id, u.full_name, u.phone
                    HAVING COUNT(o.id) >= :threshold
                    ORDER BY COUNT(o.id) DESC, u.id
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM (
                        SELECT o.customer_id
                        FROM orders o
                        JOIN users u ON u.id = o.customer_id
                        WHERE o.status = 'CANCELLED'
                          AND o.cancelled_by = 'CUSTOMER'
                          AND o.cancelled_at >= :start
                          AND o.cancelled_at < :end
                        GROUP BY o.customer_id
                        HAVING COUNT(o.id) >= :threshold
                    ) flagged_customers
                    """,
            nativeQuery = true
    )
    Page<CustomerCancellationSummary> findCustomerCancellationWarnings(
            @Param("start") OffsetDateTime start,
            @Param("end") OffsetDateTime end,
            @Param("threshold") int threshold,
            Pageable pageable
    );

    List<Order> findAllByCustomer_IdInAndStatusAndCancelledByAndCancelledAtGreaterThanEqualAndCancelledAtLessThanOrderByCancelledAtDesc(
            List<UUID> customerIds,
            OrderStatus status,
            OrderActor cancelledBy,
            OffsetDateTime start,
            OffsetDateTime end
    );

    interface CustomerCancellationSummary {
        UUID getCustomerId();

        String getCustomerName();

        String getCustomerPhone();

        Long getCancellationCount();

        Long getCodCancellationCount();
    }

    @Query("""
            SELECT COALESCE(SUM(o.totalAmount), 0.00)
            FROM Order o
            WHERE o.branch.id = :branchId
              AND o.status = :status
              AND o.completedAt >= :start
              AND o.completedAt < :end
            """)
    BigDecimal sumCompletedRevenue(
            @Param("branchId") UUID branchId,
            @Param("status") OrderStatus status,
            @Param("start") OffsetDateTime start,
            @Param("end") OffsetDateTime end
    );

    long countByBranch_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            UUID branchId,
            OffsetDateTime start,
            OffsetDateTime end
    );

    @Query("""
            SELECT COUNT(o) AS totalOrders,
                   SUM(CASE WHEN o.status = :completedStatus
                       THEN 1 ELSE 0 END) AS completedOrders,
                   SUM(CASE WHEN o.status = :cancelledStatus
                       THEN 1 ELSE 0 END) AS cancelledOrders
            FROM Order o
            WHERE o.branch.id = :branchId
              AND o.createdAt >= :start
              AND o.createdAt < :end
            """)
    DailyOrderStatistics getDailyOrderStatistics(
            @Param("branchId") UUID branchId,
            @Param("completedStatus") OrderStatus completedStatus,
            @Param("cancelledStatus") OrderStatus cancelledStatus,
            @Param("start") OffsetDateTime start,
            @Param("end") OffsetDateTime end
    );

    interface DailyOrderStatistics {
        Long getTotalOrders();

        Long getCompletedOrders();

        Long getCancelledOrders();
    }

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'PROCESSING',
            processing_at = now(),
            updated_at = now()
        WHERE id = :orderId
        AND branch_id = :branchId
        AND status = 'PENDING'
        AND (
            payment_method = 'COD'
            OR payment_status = 'PAID'
        )
        """, nativeQuery = true)
    int confirmPendingOrder(
            @Param("orderId") UUID orderId,
            @Param("branchId") UUID branchId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE orders
        SET status = 'SHIPPING',
            shipped_at = now(),
            updated_at = now()
        WHERE id = :orderId
          AND branch_id = :branchId
          AND status = 'PROCESSING'
          AND delivery_type = 'DELIVERY'
        """, nativeQuery = true)
    int dispatchOrder(
        @Param("orderId") UUID orderId,
        @Param("branchId") UUID branchId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'READY_FOR_PICKUP',
            updated_at = now()
        WHERE id = :orderId
          AND branch_id = :branchId
          AND status = 'PROCESSING'
          AND delivery_type = 'PICKUP'
        """, nativeQuery = true)
    int markReadyForPickup(
        @Param("orderId") UUID orderId,
        @Param("branchId") UUID branchId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'DELIVERED_PENDING_CONFIRMATION',
        delivered_at = now(),
        payment_status = CASE
            WHEN payment_method = 'COD' THEN 'PAID'::payment_status
            ELSE payment_status
        END,
        paid_at = CASE
            WHEN payment_method = 'COD' THEN now()
            ELSE paid_at
        END,
        paid_confirmed_by = CASE
            WHEN payment_method = 'COD' THEN :accountId
            ELSE paid_confirmed_by
        END,
        delivery_failed_reason = NULL,
        updated_at = now()
        WHERE id = :orderId
          AND branch_id = :branchId
          AND (
          (delivery_type = 'DELIVERY' AND status = 'SHIPPING')
          OR (delivery_type = 'PICKUP' AND status = 'READY_FOR_PICKUP')
          )
        """, nativeQuery = true)
    int markOrderHandedOver(
        @Param("orderId") UUID orderId,
        @Param("branchId") UUID branchId,
        @Param("accountId") UUID accountId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'COMPLETED',
        completed_at = now(),
        updated_at = now()
        WHERE id = :orderId
          AND customer_id = :customerId
          AND status = 'DELIVERED_PENDING_CONFIRMATION'
        """, nativeQuery = true)
    int confirmDeliveredOrder(
        @Param("orderId") UUID orderId,
        @Param("customerId") UUID customerId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'COMPLETED',
            completed_at = now(),
            payment_status = CASE
                WHEN payment_method = 'COD' THEN 'PAID'::payment_status
                ELSE payment_status
            END,
            paid_at = CASE
                WHEN payment_method = 'COD' THEN now()
                ELSE paid_at
            END,
            paid_confirmed_by = CASE
                WHEN payment_method = 'COD' THEN :customerId
                ELSE paid_confirmed_by
            END,
            updated_at = now()
        WHERE id = :orderId
          AND customer_id = :customerId
          AND delivery_type = 'PICKUP'
          AND status = 'READY_FOR_PICKUP'
        """, nativeQuery = true)
    int confirmPickupOrder(
        @Param("orderId") UUID orderId,
        @Param("customerId") UUID customerId
    );

    @Modifying
    @Query(value = """
        UPDATE orders
        SET status = 'COMPLETED',
        completed_at = now(),
        updated_at = now()
        WHERE status = 'DELIVERED_PENDING_CONFIRMATION'
          AND delivered_at <= now() - INTERVAL '72 hours'
        """, nativeQuery = true)
    int completeOrdersPastConfirmationDeadline();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'CANCELLED',
            cancelled_by = CAST(:actor AS order_actor),
            cancel_reason = :reason,
            cancelled_at = now(),
            payment_status = CASE
                WHEN payment_method = 'VNPAY' AND payment_status = 'PAID'
                    THEN 'REFUND_PENDING'::payment_status
                ELSE payment_status
            END,
            refund_required = CASE
                WHEN payment_method = 'VNPAY' AND payment_status = 'PAID'
                    THEN true
                ELSE refund_required
            END,
            updated_at = now()
        WHERE id = :orderId
          AND branch_id = :branchId
          AND status IN ('PENDING', 'PROCESSING')
        """, nativeQuery = true)
    int cancelBeforeDispatch(
        @Param("orderId") UUID orderId,
        @Param("branchId") UUID branchId,
        @Param("actor") String actor,
        @Param("reason") String reason
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'CANCELLED',
            cancelled_by = CAST(:actor AS order_actor),
            cancel_reason = :reason,
            cancelled_at = now(),
            payment_status = CASE
                WHEN payment_method = 'VNPAY' AND payment_status = 'PAID'
                    THEN 'REFUND_PENDING'::payment_status
                ELSE payment_status
            END,
            refund_required = CASE
                WHEN payment_method = 'VNPAY' AND payment_status = 'PAID'
                    THEN true
                ELSE refund_required
            END,
            updated_at = now()
        WHERE id = :orderId
          AND customer_id = :customerId
          AND status = 'PENDING'
        """, nativeQuery = true)
    int cancelByCustomerBeforeDispatch(
        @Param("orderId") UUID orderId,
        @Param("customerId") UUID customerId,
        @Param("actor") String actor,
        @Param("reason") String reason
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE payments
        SET refund_required = true,
            updated_at = now()
        WHERE order_id = :orderId
          AND status = 'SUCCEEDED'
        """, nativeQuery = true)
    int markPaymentRefundRequired(@Param("orderId") UUID orderId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET payment_status = CASE
                WHEN status = 'CANCELLED' THEN 'REFUND_PENDING'::payment_status
                ELSE 'PAID'::payment_status
            END,
            refund_required = CASE
                WHEN status = 'CANCELLED' THEN true
                ELSE refund_required
            END,
            paid_at = CASE
                WHEN status = 'CANCELLED' THEN paid_at
                ELSE now()
            END,
            updated_at = now()
        WHERE id = :orderId
        """, nativeQuery = true)
    int recordSuccessfulVnpayPayment(@Param("orderId") UUID orderId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE payments
        SET refund_required = true,
            updated_at = now()
        WHERE order_id = :orderId
          AND status = 'SUCCEEDED'
          AND EXISTS (
              SELECT 1
              FROM orders
              WHERE id = :orderId
                AND status = 'CANCELLED'
                AND payment_status = 'REFUND_PENDING'
          )
        """, nativeQuery = true)
    int markPaymentRefundRequiredForCancelledOrder(@Param("orderId") UUID orderId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET payment_status = 'REFUNDED',
            refund_required = false,
            refund_reference = :refundReference,
            refunded_at = now(),
            refunded_by = :adminId,
            updated_at = now()
        WHERE id = :orderId
          AND status = 'CANCELLED'
          AND payment_status = 'REFUND_PENDING'
          AND refund_required = true
        """, nativeQuery = true)
    int completeRefund(
        @Param("orderId") UUID orderId,
        @Param("adminId") UUID adminId,
        @Param("refundReference") String refundReference
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE payments
        SET refund_required = false,
            updated_at = now()
        WHERE order_id = :orderId
          AND status = 'SUCCEEDED'
          AND refund_required = true
        """, nativeQuery = true)
    int clearPaymentRefundRequired(@Param("orderId") UUID orderId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'DELIVERY_FAILED',
            delivery_failed_reason = :reason,
            updated_at = now()
        WHERE id = :orderId
          AND branch_id = :branchId
          AND status = 'SHIPPING'
        """, nativeQuery = true)
    int markDeliveryFailed(
        @Param("orderId") UUID orderId,
        @Param("branchId") UUID branchId,
        @Param("reason") String reason
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
        UPDATE orders
        SET status = 'SHIPPING',
            delivery_failed_reason = NULL,
            updated_at = now()
        WHERE id = :orderId
          AND branch_id = :branchId
          AND status = 'DELIVERY_FAILED'
        """, nativeQuery = true)
    int retryDelivery(
        @Param("orderId") UUID orderId,
        @Param("branchId") UUID branchId
    );

}
