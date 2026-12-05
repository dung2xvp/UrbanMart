package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.BranchRestockSuggestionResponse;
import com.haui.UrbanMart.repository.StockForecastRepository.StockForecastRow;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StockForecastCalculatorTest {

    @Test
    void calculatesSevenDayTargetAndSubtractsReservedExpiredAndInboundStock() {
        var result = StockForecastCalculator.calculate(row(
                10, 2, 2, 30, 1, 1
        )).orElseThrow();

        assertEquals(7, result.availableStock());
        assertEquals(9, result.targetStock());
        assertEquals(1, result.suggestedQuantity());
        assertEquals(BranchRestockSuggestionResponse.Confidence.MEDIUM, result.confidence());
        assertEquals("1.00", result.averageDailySales().toPlainString());
    }

    @Test
    void roundsFractionalSevenDayDemandUpToWholeUnits() {
        var result = StockForecastCalculator.calculate(row(
                0, 0, 2, 1, 0, 0
        )).orElseThrow();

        assertEquals(3, result.targetStock());
        assertEquals(3, result.suggestedQuantity());
    }

    @Test
    void coldStartUsesMinimumStockAndMarksLowConfidence() {
        var result = StockForecastCalculator.calculate(row(
                8, 0, 10, 0, 0, 1
        )).orElseThrow();

        assertEquals(9, result.availableStock() + result.inboundApprovedQuantity());
        assertEquals(1, result.suggestedQuantity());
        assertEquals(BranchRestockSuggestionResponse.Confidence.LOW, result.confidence());
    }

    @Test
    void doesNotSuggestColdStartProductWhenInboundStockCoversMinimum() {
        assertTrue(StockForecastCalculator.calculate(row(
                8, 0, 10, 0, 0, 2
        )).isEmpty());
    }

    @Test
    void excludesExpiredAndReservedStockWithoutNegativeAvailableQuantity() {
        var result = StockForecastCalculator.calculate(row(
                3, 5, 1, 0, 4, 0
        )).orElseThrow();

        assertEquals(0, result.availableStock());
        assertEquals(1, result.suggestedQuantity());
    }

    @Test
    void doesNotSuggestWhenAvailableAndIncomingStockMeetTarget() {
        assertFalse(StockForecastCalculator.calculate(row(
                12, 0, 2, 30, 0, 0
        )).isPresent());
    }

    private StockForecastRow row(
            int stock,
            int reserved,
            int minimum,
            long sold,
            int expired,
            int inbound
    ) {
        return new StockForecastRow(
                UUID.randomUUID(),
                "Sản phẩm kiểm thử",
                "TEST-01",
                "hộp",
                stock,
                reserved,
                minimum,
                sold,
                expired,
                inbound
        );
    }
}
