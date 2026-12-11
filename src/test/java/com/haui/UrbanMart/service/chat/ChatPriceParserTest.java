package com.haui.UrbanMart.service.chat;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatPriceParserTest {

    @Test
    void extractsMaxPriceFromVndAndKShortcuts() {
        ChatPriceParser.PriceRange vnd = ChatPriceParser.extractPriceRange(
                "Tìm giúp mình các loại bia dưới 25.000đ/lon"
        );
        assertNull(vnd.minPrice());
        assertEquals(0, BigDecimal.valueOf(25000).compareTo(vnd.maxPrice()));

        ChatPriceParser.PriceRange k = ChatPriceParser.extractPriceRange("Tìm sữa dưới 25k");
        assertNull(k.minPrice());
        assertEquals(0, BigDecimal.valueOf(25000).compareTo(k.maxPrice()));
    }

    @Test
    void extractsMinAndRangePrices() {
        ChatPriceParser.PriceRange range = ChatPriceParser.extractPriceRange(
                "Tìm thịt bò từ 50k đến 150k"
        );
        assertEquals(0, BigDecimal.valueOf(50000).compareTo(range.minPrice()));
        assertEquals(0, BigDecimal.valueOf(150000).compareTo(range.maxPrice()));

        ChatPriceParser.PriceRange minOnly = ChatPriceParser.extractPriceRange("Nước mắm trên 100k");
        assertEquals(0, BigDecimal.valueOf(100000).compareTo(minOnly.minPrice()));
        assertNull(minOnly.maxPrice());
    }

    @Test
    void ignoresWeightVolumeAndModelNumbers() {
        ChatPriceParser.PriceRange none = ChatPriceParser.extractPriceRange(
                "Bia 1664 Blanc lon 330ml và Đùi gà khay 500g"
        );
        assertTrue(none.isEmpty());
        assertEquals(Optional.empty(), ChatPriceParser.extractSingleAmount("Đùi gà khay 500g lon 330ml"));
    }

    @Test
    void extractsSingleCartAmountAndStripsPriceExpressions() {
        Optional<BigDecimal> amount = ChatPriceParser.extractSingleAmount(
                "Đơn hàng của mình đang 180k thì dùng được voucher nào?"
        );
        assertTrue(amount.isPresent());
        assertEquals(0, BigDecimal.valueOf(180000).compareTo(amount.get()));

        String stripped = ChatPriceParser.stripPriceExpressions("Tìm giúp mình các loại bia dưới 25.000đ/lon");
        assertTrue(stripped.contains("bia"));
        assertTrue(!stripped.contains("25000"));
    }
}
