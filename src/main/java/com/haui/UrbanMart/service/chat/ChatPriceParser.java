package com.haui.UrbanMart.service.chat;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChatPriceParser {

    private static final String NUMBER_TOKEN = "(\\d+(?:[.,]\\d{1,3})*)";
    private static final String UNIT_TOKEN = "\\s*(k|nghin|ngan|vnd|d)(?:\\b|(?=/)|(?![\\p{L}]))";

    private static final Pattern RANGE_PATTERN = Pattern.compile(
            "(?:tu\\s+)?" + NUMBER_TOKEN + UNIT_TOKEN + "\\s*(?:den|toi|-)\\s*" + NUMBER_TOKEN + UNIT_TOKEN
    );
    private static final Pattern MAX_PATTERN = Pattern.compile(
            "(?:duoi|nho hon|toi da|khong qua|<=)\\s*" + NUMBER_TOKEN + UNIT_TOKEN
    );
    private static final Pattern MIN_PATTERN = Pattern.compile(
            "(?:tren|lon hon|toi thieu|tu|>=)\\s*" + NUMBER_TOKEN + UNIT_TOKEN
    );
    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "\\b" + NUMBER_TOKEN + UNIT_TOKEN
    );

    private ChatPriceParser() {
    }

    public record PriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        public boolean isEmpty() {
            return minPrice == null && maxPrice == null;
        }
    }

    public static PriceRange extractPriceRange(String message) {
        if (message == null || message.isBlank()) {
            return new PriceRange(null, null);
        }
        String normalized = normalize(message);

        Matcher rangeMatcher = RANGE_PATTERN.matcher(normalized);
        if (rangeMatcher.find()) {
            BigDecimal first = parseAmount(rangeMatcher.group(1), rangeMatcher.group(2));
            BigDecimal second = parseAmount(rangeMatcher.group(3), rangeMatcher.group(4));
            if (first != null && second != null) {
                return first.compareTo(second) <= 0
                        ? new PriceRange(first, second)
                        : new PriceRange(second, first);
            }
        }

        BigDecimal min = null;
        BigDecimal max = null;
        Matcher maxMatcher = MAX_PATTERN.matcher(normalized);
        if (maxMatcher.find()) {
            max = parseAmount(maxMatcher.group(1), maxMatcher.group(2));
        }
        Matcher minMatcher = MIN_PATTERN.matcher(normalized);
        if (minMatcher.find()) {
            min = parseAmount(minMatcher.group(1), minMatcher.group(2));
        }
        return new PriceRange(min, max);
    }

    public static Optional<BigDecimal> extractSingleAmount(String message) {
        if (message == null || message.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalize(message);
        Matcher matcher = AMOUNT_PATTERN.matcher(normalized);
        if (!matcher.find()) {
            return Optional.empty();
        }
        return Optional.ofNullable(parseAmount(matcher.group(1), matcher.group(2)));
    }

    public static String stripPriceExpressions(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String normalized = normalize(message);
        String stripped = RANGE_PATTERN.matcher(normalized).replaceAll(" ");
        stripped = MAX_PATTERN.matcher(stripped).replaceAll(" ");
        stripped = MIN_PATTERN.matcher(stripped).replaceAll(" ");
        return stripped.replaceAll("/\\p{L}+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static BigDecimal parseAmount(String numberRaw, String unit) {
        if (numberRaw == null || unit == null) {
            return null;
        }
        String digits;
        if ("k".equals(unit) || "nghin".equals(unit) || "ngan".equals(unit)) {
            String normalizedDecimal = numberRaw.replace(',', '.');
            try {
                BigDecimal value = new BigDecimal(normalizedDecimal);
                return value.multiply(BigDecimal.valueOf(1000)).stripTrailingZeros();
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        digits = numberRaw.replace(".", "").replace(",", "");
        try {
            return new BigDecimal(digits);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replaceAll("\\s+", " ")
                .trim();
    }
}
