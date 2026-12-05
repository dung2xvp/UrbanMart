package com.haui.UrbanMart.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class StockForecastRepository {

    private final JdbcTemplate jdbcTemplate;

    public StockForecastRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<StockForecastRow> findBranchForecastData(UUID branchId) {
        return jdbcTemplate.query("""
                WITH recent_sales AS (
                    SELECT item.product_id,
                           SUM(item.quantity) AS sold_quantity
                    FROM order_items item
                    JOIN orders order_row ON order_row.id = item.order_id
                    WHERE order_row.branch_id = ?
                      AND order_row.status = 'COMPLETED'
                      AND order_row.completed_at >= now() - INTERVAL '30 days'
                      AND order_row.completed_at < now()
                      AND item.product_id IS NOT NULL
                    GROUP BY item.product_id
                )
                SELECT product.id AS product_id,
                       product.name AS product_name,
                       product.sku,
                       product.unit,
                       inventory.stock_quantity,
                       inventory.reserved_quantity,
                       inventory.min_stock_level,
                       COALESCE(sales.sold_quantity, 0) AS sold_quantity,
                       COALESCE(expired.quantity, 0) AS expired_quantity,
                       COALESCE(inbound.quantity, 0) AS inbound_quantity
                FROM branch_inventory inventory
                JOIN products product ON product.id = inventory.product_id
                LEFT JOIN recent_sales sales ON sales.product_id = product.id
                LEFT JOIN LATERAL (
                    SELECT SUM(lot.quantity) AS quantity
                    FROM branch_inventory_lots lot
                    WHERE lot.inventory_id = inventory.id
                      AND lot.expiry_date < CURRENT_DATE
                ) expired ON TRUE
                LEFT JOIN LATERAL (
                    SELECT SUM(GREATEST(item.approved_quantity - item.received_quantity, 0))
                           AS quantity
                    FROM stock_request_items item
                    JOIN stock_requests request ON request.id = item.stock_request_id
                    WHERE request.branch_id = inventory.branch_id
                      AND item.product_id = inventory.product_id
                      AND request.status IN ('APPROVED', 'PARTIALLY_RECEIVED')
                ) inbound ON TRUE
                WHERE inventory.branch_id = ?
                  AND product.status = 'ACTIVE'
                ORDER BY product.name, product.id
                """,
                (resultSet, rowNumber) -> new StockForecastRow(
                        resultSet.getObject("product_id", UUID.class),
                        resultSet.getString("product_name"),
                        resultSet.getString("sku"),
                        resultSet.getString("unit"),
                        resultSet.getInt("stock_quantity"),
                        resultSet.getInt("reserved_quantity"),
                        resultSet.getInt("min_stock_level"),
                        resultSet.getLong("sold_quantity"),
                        resultSet.getInt("expired_quantity"),
                        resultSet.getInt("inbound_quantity")
                ),
                branchId,
                branchId
        );
    }

    public record StockForecastRow(
            UUID productId,
            String productName,
            String sku,
            String unit,
            int stockQuantity,
            int reservedQuantity,
            int minStockLevel,
            long soldLast30Days,
            int expiredQuantity,
            int inboundApprovedQuantity
    ) {
    }
}
