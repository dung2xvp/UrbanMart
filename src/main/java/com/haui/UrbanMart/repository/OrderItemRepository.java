package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.OrderItem;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.ProductStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {
    List<OrderItem> findAllByOrder_IdOrderByProduct_IdAsc(UUID orderId);

    int countByOrder_Id(UUID orderId);

    boolean existsByOrder_IdAndProduct_Id(UUID orderId, UUID productId);

    @Query("""
            SELECT item.product.id AS productId,
                   SUM(item.quantity) AS quantitySold
            FROM OrderItem item
            WHERE item.order.branch.id = :branchId
              AND item.order.status = :orderStatus
              AND item.product.status = :productStatus
            GROUP BY item.product.id
            ORDER BY SUM(item.quantity) DESC, item.product.id ASC
            """)
    List<BestSellingProduct> findBestSellingProducts(
            @Param("branchId") UUID branchId,
            @Param("orderStatus") OrderStatus orderStatus,
            @Param("productStatus") ProductStatus productStatus,
            Pageable pageable
    );

    interface BestSellingProduct {
        UUID getProductId();

        Long getQuantitySold();
    }

    @Query(value = """
            SELECT CAST(EXTRACT(HOUR FROM order_row.completed_at
                                AT TIME ZONE 'Asia/Ho_Chi_Minh') AS INTEGER) AS hour,
                   SUM(order_row.total_amount) AS revenue,
                   COUNT(*) AS "orderCount"
            FROM orders order_row
            WHERE order_row.branch_id = :branchId
              AND order_row.status = 'COMPLETED'
              AND order_row.completed_at >= :start
              AND order_row.completed_at < :end
            GROUP BY hour
            ORDER BY hour
            """, nativeQuery = true)
    List<HourlyRevenue> findHourlyRevenue(
            @Param("branchId") UUID branchId,
            @Param("start") OffsetDateTime start,
            @Param("end") OffsetDateTime end
    );

    @Query(value = """
            SELECT item.product_id AS "productId",
                   MAX(item.sku) AS sku,
                   MAX(item.product_name) AS "productName",
                   MAX(item.image_url) AS "imageUrl",
                   SUM(item.quantity) AS "quantitySold",
                   SUM(item.total_price) AS "totalRevenue"
            FROM order_items item
            JOIN orders order_row ON order_row.id = item.order_id
            WHERE order_row.branch_id = :branchId
              AND order_row.status = 'COMPLETED'
              AND order_row.completed_at >= :start
              AND order_row.completed_at < :end
              AND item.product_id IS NOT NULL
            GROUP BY item.product_id
            ORDER BY SUM(item.quantity) DESC, MAX(item.product_name) ASC, item.product_id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<TopSellingProduct> findTopSellingProducts(
            @Param("branchId") UUID branchId,
            @Param("start") OffsetDateTime start,
            @Param("end") OffsetDateTime end,
            @Param("limit") int limit
    );

    interface HourlyRevenue {
        Integer getHour();

        BigDecimal getRevenue();

        Long getOrderCount();
    }

    interface TopSellingProduct {
        UUID getProductId();

        String getSku();

        String getProductName();

        String getImageUrl();

        Long getQuantitySold();

        BigDecimal getTotalRevenue();
    }
}
