package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.BranchRestockSuggestionResponse;
import com.haui.UrbanMart.repository.StockForecastRepository.StockForecastRow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

final class StockForecastCalculator {

    static final int SALES_WINDOW_DAYS = 30;
    static final int TARGET_COVERAGE_DAYS = 7;

    private StockForecastCalculator() {
    }

    static Optional<BranchRestockSuggestionResponse.Suggestion> calculate(
            StockForecastRow row
    ) {
        long expired = Math.max(0L, row.expiredQuantity());
        long reserved = Math.max(0L, row.reservedQuantity());
        long available = Math.max(0L, (long) row.stockQuantity() - reserved - expired);
        long inbound = Math.max(0L, row.inboundApprovedQuantity());
        long sales = Math.max(0L, row.soldLast30Days());
        long minimum = Math.max(0L, row.minStockLevel());

        long target;
        if (sales == 0) {
            target = minimum;
            if (available + inbound >= minimum) {
                return Optional.empty();
            }
        } else {
            long demandForCoverage = BigDecimal.valueOf(sales)
                    .multiply(BigDecimal.valueOf(TARGET_COVERAGE_DAYS))
                    .divide(
                            BigDecimal.valueOf(SALES_WINDOW_DAYS),
                            0,
                            RoundingMode.CEILING
                    )
                    .longValueExact();
            target = Math.min(Integer.MAX_VALUE, demandForCoverage + minimum);
        }

        long suggested = Math.max(0L, target - available - inbound);
        if (suggested == 0) {
            return Optional.empty();
        }

        return Optional.of(new BranchRestockSuggestionResponse.Suggestion(
                row.productId(),
                row.productName(),
                row.sku(),
                row.unit(),
                sales,
                BigDecimal.valueOf(sales)
                        .divide(BigDecimal.valueOf(SALES_WINDOW_DAYS), 2, RoundingMode.HALF_UP),
                row.stockQuantity(),
                row.reservedQuantity(),
                row.expiredQuantity(),
                toQuantity(available),
                toQuantity(inbound),
                row.minStockLevel(),
                toQuantity(target),
                toQuantity(suggested),
                sales == 0
                        ? BranchRestockSuggestionResponse.Confidence.LOW
                        : BranchRestockSuggestionResponse.Confidence.MEDIUM,
                0,
                ""
        ));
    }

    private static int toQuantity(long quantity) {
        return (int) Math.min(Integer.MAX_VALUE, quantity);
    }
}
