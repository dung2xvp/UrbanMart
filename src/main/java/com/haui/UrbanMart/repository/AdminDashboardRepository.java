package com.haui.UrbanMart.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AdminDashboardRepository {

    private final JdbcTemplate jdbcTemplate;

    public StatsRow getStats(
            OffsetDateTime start,
            OffsetDateTime end,
            OffsetDateTime previousStart,
            OffsetDateTime previousEnd,
            UUID branchId
    ) {
        return jdbcTemplate.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM branches b
                     WHERE b.is_warehouse = false
                       AND (?::uuid IS NULL OR b.id = ?::uuid)) AS total_branches,
                    COALESCE(SUM(o.total_amount) FILTER (
                        WHERE o.completed_at >= ? AND o.completed_at < ?
                    ), 0) AS current_gmv,
                    COALESCE(SUM(o.total_amount) FILTER (
                        WHERE o.completed_at >= ? AND o.completed_at < ?
                    ), 0) AS previous_gmv,
                    COUNT(o.id) FILTER (
                        WHERE o.completed_at >= ? AND o.completed_at < ?
                    ) AS current_orders,
                    COUNT(o.id) FILTER (
                        WHERE o.completed_at >= ? AND o.completed_at < ?
                    ) AS previous_orders,
                    COUNT(o.id) FILTER (
                        WHERE o.completed_at >= ? AND o.completed_at < ?
                          AND o.estimated_delivery_time IS NOT NULL
                    ) AS on_time_eligible,
                    COUNT(o.id) FILTER (
                        WHERE o.completed_at >= ? AND o.completed_at < ?
                          AND o.estimated_delivery_time IS NOT NULL
                          AND o.completed_at <= o.estimated_delivery_time
                    ) AS on_time_orders
                FROM orders o
                WHERE o.status = 'COMPLETED'
                  AND (?::uuid IS NULL OR o.branch_id = ?::uuid)
                  AND (
                    (o.completed_at >= ? AND o.completed_at < ?)
                    OR (o.completed_at >= ? AND o.completed_at < ?)
                  )
                """, (rs, rowNum) -> new StatsRow(
                rs.getLong("total_branches"),
                rs.getBigDecimal("current_gmv"),
                rs.getBigDecimal("previous_gmv"),
                rs.getLong("current_orders"),
                rs.getLong("previous_orders"),
                rs.getLong("on_time_eligible"),
                rs.getLong("on_time_orders")
        ), branchId, branchId, start, end, previousStart, previousEnd, start, end,
                previousStart, previousEnd, start, end, start, end, branchId, branchId,
                start, end, previousStart, previousEnd);
    }

    public BigDecimal getTargetGmv(UUID branchId) {
        return jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(b.target_revenue), 0)
                FROM branches b
                WHERE b.is_warehouse = false
                  AND b.status = 'ACTIVE'
                  AND (?::uuid IS NULL OR b.id = ?::uuid)
                """, BigDecimal.class, branchId, branchId);
    }

    public long countActiveCustomers() {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM users
                WHERE role = 'CUSTOMER'
                  AND status = 'ACTIVE'
                """, Long.class);
        return count == null ? 0 : count;
    }

    public RetentionRow getRetention(
            OffsetDateTime start,
            OffsetDateTime end,
            OffsetDateTime previousStart,
            OffsetDateTime previousEnd,
            UUID branchId
    ) {
        return jdbcTemplate.queryForObject("""
                WITH previous_customers AS (
                    SELECT DISTINCT customer_id
                    FROM orders
                    WHERE status = 'COMPLETED'
                      AND completed_at >= ? AND completed_at < ?
                      AND (?::uuid IS NULL OR branch_id = ?::uuid)
                ),
                current_customers AS (
                    SELECT DISTINCT customer_id
                    FROM orders
                    WHERE status = 'COMPLETED'
                      AND completed_at >= ? AND completed_at < ?
                      AND (?::uuid IS NULL OR branch_id = ?::uuid)
                )
                SELECT COUNT(*) AS previous_customers,
                       COUNT(*) FILTER (
                           WHERE current_customers.customer_id IS NOT NULL
                       ) AS retained_customers
                FROM previous_customers
                LEFT JOIN current_customers USING (customer_id)
                """, (rs, rowNum) -> new RetentionRow(
                rs.getLong("previous_customers"),
                rs.getLong("retained_customers")
        ), previousStart, previousEnd, branchId, branchId, start, end, branchId, branchId);
    }

    public List<RevenueBucketRow> getRevenueBuckets(
            String truncation,
            OffsetDateTime start,
            OffsetDateTime end,
            UUID branchId
    ) {
        return jdbcTemplate.query("""
                SELECT DATE_TRUNC(?, o.completed_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date
                           AS bucket_date,
                       COALESCE(SUM(o.total_amount), 0) AS revenue,
                       COUNT(*) AS order_count
                FROM orders o
                WHERE o.status = 'COMPLETED'
                  AND o.completed_at >= ? AND o.completed_at < ?
                  AND (?::uuid IS NULL OR o.branch_id = ?::uuid)
                GROUP BY bucket_date
                ORDER BY bucket_date
                """, (rs, rowNum) -> new RevenueBucketRow(
                rs.getObject("bucket_date", LocalDate.class),
                rs.getBigDecimal("revenue"),
                rs.getLong("order_count")
        ), truncation, start, end, branchId, branchId);
    }

    public List<HourlyRevenueRow> getHourlyRevenue(
            OffsetDateTime start,
            OffsetDateTime end,
            UUID branchId
    ) {
        return jdbcTemplate.query("""
                SELECT CAST(EXTRACT(HOUR FROM o.completed_at
                                    AT TIME ZONE 'Asia/Ho_Chi_Minh') AS INTEGER) AS hour,
                       COALESCE(SUM(o.total_amount), 0) AS revenue,
                       COUNT(*) AS order_count
                FROM orders o
                WHERE o.status = 'COMPLETED'
                  AND o.completed_at >= ? AND o.completed_at < ?
                  AND (?::uuid IS NULL OR o.branch_id = ?::uuid)
                GROUP BY hour
                ORDER BY hour
                """, (rs, rowNum) -> new HourlyRevenueRow(
                rs.getInt("hour"),
                rs.getBigDecimal("revenue"),
                rs.getLong("order_count")
        ), start, end, branchId, branchId);
    }

    public long countCategories() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM categories", Long.class);
        return count == null ? 0 : count;
    }

    public BigDecimal getCategoryRevenueTotal(
            OffsetDateTime start,
            OffsetDateTime end,
            UUID branchId
    ) {
        BigDecimal total = jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(oi.total_price), 0)
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                JOIN products p ON p.id = oi.product_id
                WHERE o.status = 'COMPLETED'
                  AND o.completed_at >= ? AND o.completed_at < ?
                  AND p.category_id IS NOT NULL
                  AND (?::uuid IS NULL OR o.branch_id = ?::uuid)
                """, BigDecimal.class, start, end, branchId, branchId);
        return total == null ? BigDecimal.ZERO : total;
    }

    public List<CategoryRevenueRow> getCategoryRevenue(
            OffsetDateTime start,
            OffsetDateTime end,
            UUID branchId,
            int limit
    ) {
        return jdbcTemplate.query("""
                SELECT c.id AS category_id,
                       c.name AS category_name,
                       COALESCE(SUM(oi.total_price), 0) AS revenue
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                JOIN products p ON p.id = oi.product_id
                JOIN categories c ON c.id = p.category_id
                WHERE o.status = 'COMPLETED'
                  AND o.completed_at >= ? AND o.completed_at < ?
                  AND (?::uuid IS NULL OR o.branch_id = ?::uuid)
                GROUP BY c.id, c.name
                ORDER BY SUM(oi.total_price) DESC, c.name, c.id
                LIMIT ?
                """, (rs, rowNum) -> new CategoryRevenueRow(
                rs.getObject("category_id", UUID.class),
                rs.getString("category_name"),
                rs.getBigDecimal("revenue")
        ), start, end, branchId, branchId, limit);
    }

    public long countBranches(UUID branchId) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM branches
                WHERE is_warehouse = false
                  AND (?::uuid IS NULL OR id = ?::uuid)
                """, Long.class, branchId, branchId);
        return count == null ? 0 : count;
    }

    public List<BranchRevenueRow> getTopBranches(
            OffsetDateTime start,
            OffsetDateTime end,
            OffsetDateTime previousStart,
            OffsetDateTime previousEnd,
            UUID branchId,
            int limit
    ) {
        return jdbcTemplate.query("""
                WITH current_revenue AS (
                    SELECT branch_id, SUM(total_amount) AS revenue
                    FROM orders
                    WHERE status = 'COMPLETED'
                      AND completed_at >= ? AND completed_at < ?
                    GROUP BY branch_id
                ),
                previous_revenue AS (
                    SELECT branch_id, SUM(total_amount) AS revenue
                    FROM orders
                    WHERE status = 'COMPLETED'
                      AND completed_at >= ? AND completed_at < ?
                    GROUP BY branch_id
                )
                SELECT b.id AS branch_id,
                       b.name AS branch_name,
                       b.address AS branch_address,
                       b.target_revenue,
                       COALESCE(current_revenue.revenue, 0) AS revenue,
                       COALESCE(previous_revenue.revenue, 0) AS previous_revenue
                FROM branches b
                LEFT JOIN current_revenue ON current_revenue.branch_id = b.id
                LEFT JOIN previous_revenue ON previous_revenue.branch_id = b.id
                WHERE b.is_warehouse = false
                  AND (?::uuid IS NULL OR b.id = ?::uuid)
                ORDER BY revenue DESC, b.name, b.id
                LIMIT ?
                """, (rs, rowNum) -> new BranchRevenueRow(
                rs.getObject("branch_id", UUID.class),
                rs.getString("branch_name"),
                rs.getString("branch_address"),
                rs.getBigDecimal("target_revenue"),
                rs.getBigDecimal("revenue"),
                rs.getBigDecimal("previous_revenue")
        ), start, end, previousStart, previousEnd, branchId, branchId, limit);
    }

    public long countTopProducts(
            OffsetDateTime start,
            OffsetDateTime end,
            UUID categoryId,
            UUID branchId
    ) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(DISTINCT p.id)
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                JOIN products p ON p.id = oi.product_id
                WHERE o.status = 'COMPLETED'
                  AND o.completed_at >= ? AND o.completed_at < ?
                  AND (?::uuid IS NULL OR p.category_id = ?::uuid)
                  AND (?::uuid IS NULL OR o.branch_id = ?::uuid)
                """, Long.class, start, end, categoryId, categoryId, branchId, branchId);
        return count == null ? 0 : count;
    }

    public List<TopProductRow> getTopProducts(
            OffsetDateTime start,
            OffsetDateTime end,
            UUID categoryId,
            UUID branchId,
            int limit,
            int offset
    ) {
        return jdbcTemplate.query("""
                SELECT p.id AS product_id,
                       p.sku,
                       p.name AS product_name,
                       p.unit,
                       p.image_url,
                       c.id AS category_id,
                       c.name AS category_name,
                       SUM(oi.quantity) AS sold_quantity,
                       SUM(oi.total_price) AS revenue,
                       COALESCE(stock.total_stock, 0) AS total_stock,
                       COALESCE(stock.minimum_stock, 0) AS minimum_stock
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                JOIN products p ON p.id = oi.product_id
                LEFT JOIN categories c ON c.id = p.category_id
                LEFT JOIN LATERAL (
                    SELECT SUM(bi.stock_quantity) AS total_stock,
                           SUM(bi.min_stock_level) AS minimum_stock
                    FROM branch_inventory bi
                    WHERE bi.product_id = p.id
                      AND (?::uuid IS NULL OR bi.branch_id = ?::uuid)
                ) stock ON true
                WHERE o.status = 'COMPLETED'
                  AND o.completed_at >= ? AND o.completed_at < ?
                  AND (?::uuid IS NULL OR p.category_id = ?::uuid)
                  AND (?::uuid IS NULL OR o.branch_id = ?::uuid)
                GROUP BY p.id, p.sku, p.name, p.unit, p.image_url,
                         c.id, c.name, stock.total_stock, stock.minimum_stock
                ORDER BY SUM(oi.quantity) DESC, SUM(oi.total_price) DESC, p.name, p.id
                LIMIT ? OFFSET ?
                """, (rs, rowNum) -> new TopProductRow(
                rs.getObject("product_id", UUID.class),
                rs.getString("sku"),
                rs.getString("product_name"),
                rs.getString("unit"),
                rs.getString("image_url"),
                rs.getObject("category_id", UUID.class),
                rs.getString("category_name"),
                rs.getLong("sold_quantity"),
                rs.getBigDecimal("revenue"),
                rs.getLong("total_stock"),
                rs.getLong("minimum_stock")
        ), branchId, branchId, start, end, categoryId, categoryId, branchId, branchId, limit, offset);
    }

    public record StatsRow(
            long totalBranches,
            BigDecimal currentGmv,
            BigDecimal previousGmv,
            long currentOrders,
            long previousOrders,
            long onTimeEligible,
            long onTimeOrders
    ) {
    }

    public record RetentionRow(long previousCustomers, long retainedCustomers) {
    }

    public record RevenueBucketRow(LocalDate date, BigDecimal revenue, long orderCount) {
    }

    public record HourlyRevenueRow(int hour, BigDecimal revenue, long orderCount) {
    }

    public record CategoryRevenueRow(UUID id, String name, BigDecimal revenue) {
    }

    public record BranchRevenueRow(
            UUID id,
            String name,
            String address,
            BigDecimal targetRevenue,
            BigDecimal revenue,
            BigDecimal previousRevenue
    ) {
    }

    public record TopProductRow(
            UUID id,
            String sku,
            String name,
            String unit,
            String imageUrl,
            UUID categoryId,
            String categoryName,
            long soldQuantity,
            BigDecimal revenue,
            long totalStock,
            long minimumStock
    ) {
    }
}
