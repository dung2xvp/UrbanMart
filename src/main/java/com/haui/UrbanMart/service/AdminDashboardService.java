package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.AdminDashboardCategoryRevenueResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardRevenueChartResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardStatsResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardTopBranchesResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardTopProductResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.repository.AdminDashboardRepository;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminDashboardService {

    private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final DateTimeFormatter VIETNAMESE_DAY =
            DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));

    private final AdminDashboardRepository dashboardRepository;

    @Transactional(readOnly = true)
    public AdminDashboardStatsResponse getStats() {
        YearMonth currentMonth = YearMonth.now(BUSINESS_TIME_ZONE);
        return stats(
                currentMonth.atDay(1),
                currentMonth.plusMonths(1).atDay(1),
                currentMonth.minusMonths(1).atDay(1),
                currentMonth.atDay(1),
                null
        );
    }

    @Transactional(readOnly = true)
    public AdminDashboardRevenueChartResponse getRevenueChart(
            String granularity,
            LocalDate fromDate,
            LocalDate toDate,
            UUID branchId
    ) {
        String normalized = granularity == null ? "DAY" : granularity.toUpperCase(Locale.ROOT);
        if (!List.of("DAY", "WEEK", "MONTH").contains(normalized)) {
            throw new BadRequestException("granularity chỉ được nhận DAY, WEEK hoặc MONTH");
        }
        LocalDate today = LocalDate.now(BUSINESS_TIME_ZONE);
        LocalDate from = fromDate == null
                ? today.withDayOfMonth(1)
                : fromDate;
        LocalDate to = toDate == null ? today : toDate;
        if (from.isAfter(to)) {
            throw new BadRequestException("fromDate phải nhỏ hơn hoặc bằng toDate");
        }
        if (from.plusYears(2).isBefore(to)) {
            throw new BadRequestException("Khoảng thời gian biểu đồ không được vượt quá 2 năm");
        }

        OffsetDateTime start = atStartOfDay(from);
        OffsetDateTime end = atStartOfDay(to.plusDays(1));
        String truncation = switch (normalized) {
            case "WEEK" -> "week";
            case "MONTH" -> "month";
            default -> "day";
        };
        Map<LocalDate, AdminDashboardRepository.RevenueBucketRow> actualByDate = new HashMap<>();
        for (AdminDashboardRepository.RevenueBucketRow row :
                dashboardRepository.getRevenueBuckets(truncation, start, end, branchId)) {
            actualByDate.put(row.date(), row);
        }

        BigDecimal monthlyTarget = dashboardRepository.getTargetGmv(branchId);
        List<LocalDate> bucketDates = bucketDates(from, to, normalized);
        List<AdminDashboardRevenueChartResponse.SeriesPoint> series =
                new ArrayList<>(bucketDates.size());
        BigDecimal totalRevenue = ZERO;
        BigDecimal totalTarget = ZERO;
        long previousOrders = 0;
        long peakOrders = 0;
        BigDecimal peakRevenue = ZERO;
        LocalDate peakRevenueDate = null;
        for (int index = 0; index < bucketDates.size(); index++) {
            LocalDate bucketDate = bucketDates.get(index);
            AdminDashboardRepository.RevenueBucketRow actual = actualByDate.get(bucketDate);
            BigDecimal revenue = actual == null ? ZERO : actual.revenue();
            long orders = actual == null ? 0 : actual.orderCount();
            BigDecimal target = targetForBucket(monthlyTarget, bucketDate, normalized, from, to);
            BigDecimal growth = index == 0 ? null : percentageChange(orders, previousOrders);

            series.add(new AdminDashboardRevenueChartResponse.SeriesPoint(
                    bucketDate,
                    VIETNAMESE_DAY.format(bucketDate),
                    revenue,
                    target,
                    orders,
                    growth
            ));
            totalRevenue = totalRevenue.add(revenue);
            totalTarget = totalTarget.add(target);
            if (peakRevenueDate == null || revenue.compareTo(peakRevenue) > 0) {
                peakRevenue = revenue;
                peakRevenueDate = bucketDate;
            }
            peakOrders = Math.max(peakOrders, orders);
            previousOrders = orders;
        }

        long peakHour = 0;
        List<AdminDashboardRepository.HourlyRevenueRow> hourlyRows =
                dashboardRepository.getHourlyRevenue(start, end, branchId);
        BigDecimal[] hourlyRevenue = new BigDecimal[24];
        for (int hour = 0; hour < hourlyRevenue.length; hour++) {
            hourlyRevenue[hour] = ZERO;
        }
        for (AdminDashboardRepository.HourlyRevenueRow row : hourlyRows) {
            hourlyRevenue[row.hour()] = row.revenue();
        }
        BigDecimal peakTwoHourRevenue = ZERO;
        int peakTwoHourStart = 0;
        for (int hour = 0; hour < 23; hour++) {
            BigDecimal pair = hourlyRevenue[hour].add(hourlyRevenue[hour + 1]);
            if (pair.compareTo(peakTwoHourRevenue) > 0) {
                peakTwoHourRevenue = pair;
                peakTwoHourStart = hour;
            }
        }
        if (peakTwoHourRevenue.signum() > 0) {
            peakHour = peakTwoHourStart;
        }
        String peakHoursLabel = peakTwoHourRevenue.signum() == 0
                ? null
                : String.format(Locale.ROOT, "%02dh-%02dh", peakHour, peakHour + 2);

        return new AdminDashboardRevenueChartResponse(
                from,
                to,
                new AdminDashboardRevenueChartResponse.Summary(
                        peakRevenue,
                        peakRevenueDate,
                        ratio(totalRevenue, totalTarget),
                        peakOrders,
                        peakHoursLabel
                ),
                series
        );
    }

    @Transactional(readOnly = true)
    public AdminDashboardCategoryRevenueResponse getCategoryRevenue(
            int limit,
            YearMonth month,
            UUID branchId
    ) {
        validateLimit(limit, 1, 50, "limit phải nằm trong khoảng 1 đến 50");
        YearMonth period = month == null ? YearMonth.now(BUSINESS_TIME_ZONE) : month;
        OffsetDateTime start = atStartOfDay(period.atDay(1));
        OffsetDateTime end = atStartOfDay(period.plusMonths(1).atDay(1));
        return new AdminDashboardCategoryRevenueResponse(
                "T" + period.getMonthValue() + "/" + period.getYear(),
                dashboardRepository.countCategories(),
                categoryRevenueRows(start, end, branchId, limit)
        );
    }

    @Transactional(readOnly = true)
    public AdminDashboardTopBranchesResponse getTopBranches(
            int limit,
            YearMonth month,
            UUID branchId
    ) {
        validateLimit(limit, 1, 50, "limit phải nằm trong khoảng 1 đến 50");
        YearMonth period = month == null ? YearMonth.now(BUSINESS_TIME_ZONE) : month;
        OffsetDateTime start = atStartOfDay(period.atDay(1));
        OffsetDateTime end = atStartOfDay(period.plusMonths(1).atDay(1));
        OffsetDateTime previousStart = atStartOfDay(period.minusMonths(1).atDay(1));
        OffsetDateTime previousEnd = start;
        return new AdminDashboardTopBranchesResponse(
                dashboardRepository.countBranches(branchId),
                topBranchRows(start, end, previousStart, previousEnd, branchId, limit)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminDashboardTopProductResponse> getTopProducts(
            String categoryId,
            int page,
            int size,
            YearMonth month,
            UUID branchId
    ) {
        if (page < 0) {
            throw new BadRequestException("page phải từ 0 trở lên");
        }
        if (!List.of(5, 10, 20, 50).contains(size)) {
            throw new BadRequestException("size chỉ được nhận 5, 10, 20 hoặc 50");
        }
        UUID parsedCategoryId = parseCategoryId(categoryId);
        YearMonth period = month == null ? YearMonth.now(BUSINESS_TIME_ZONE) : month;
        OffsetDateTime start = atStartOfDay(period.atDay(1));
        OffsetDateTime end = atStartOfDay(period.plusMonths(1).atDay(1));
        long offset = (long) page * size;
        if (offset > Integer.MAX_VALUE) {
            throw new BadRequestException("page vượt quá giới hạn hỗ trợ");
        }
        List<AdminDashboardRepository.TopProductRow> rows =
                dashboardRepository.getTopProducts(
                        start, end, parsedCategoryId, branchId, size, (int) offset
                );
        BigDecimal totalGmv = dashboardRepository.getStats(
                start, end,
                atStartOfDay(period.minusMonths(1).atDay(1)), start,
                branchId
        ).currentGmv();
        List<AdminDashboardTopProductResponse> content = rows.stream()
                .map(row -> {
                    boolean lowStock = row.totalStock() <= row.minimumStock();
                    return new AdminDashboardTopProductResponse(
                            row.id(),
                            row.sku(),
                            row.name(),
                            row.unit(),
                            row.imageUrl(),
                            row.categoryId(),
                            row.categoryName(),
                            row.soldQuantity(),
                            row.unit(),
                            row.revenue(),
                            ratio(row.revenue(), totalGmv),
                            row.totalStock(),
                            lowStock ? "LOW" : "ABUNDANT",
                            lowStock ? "Cảnh báo" : "Dồi dào",
                            lowStock ? "LOW_STOCK" : "BEST_SELLER",
                            lowStock ? "Sắp hết tồn" : "Siêu bán chạy"
                    );
                })
                .toList();
        long totalElements = dashboardRepository.countTopProducts(
                start, end, parsedCategoryId, branchId
        );
        int totalPages = (int) ((totalElements + size - 1) / size);
        return new PageResponse<>(content, page, size, totalElements, totalPages);
    }

    @Transactional(readOnly = true)
    public ExportFile export(
            String format,
            String reportType,
            String period,
            YearMonth month,
            UUID branchId
    ) {
        String normalizedFormat = format == null ? "XLSX" : format.toUpperCase(Locale.ROOT);
        String normalizedReportType =
                reportType == null ? "SUMMARY" : reportType.toUpperCase(Locale.ROOT);
        if (!List.of("PDF", "XLSX").contains(normalizedFormat)) {
            throw new BadRequestException("format chỉ được nhận PDF hoặc XLSX");
        }
        if (!List.of("SUMMARY", "DETAILED").contains(normalizedReportType)) {
            throw new BadRequestException("reportType chỉ được nhận SUMMARY hoặc DETAILED");
        }
        String normalizedPeriod = period == null ? "MONTH" : period.toUpperCase(Locale.ROOT);
        YearMonth selectedMonth = month == null
                ? YearMonth.now(BUSINESS_TIME_ZONE)
                : month;
        LocalDate from;
        LocalDate to;
        switch (normalizedPeriod) {
            case "TODAY", "DAY" -> {
                from = LocalDate.now(BUSINESS_TIME_ZONE);
                to = from;
            }
            case "WEEK" -> {
                to = LocalDate.now(BUSINESS_TIME_ZONE);
                from = to.with(DayOfWeek.MONDAY);
            }
            case "MONTH" -> {
                from = selectedMonth.atDay(1);
                to = selectedMonth.atEndOfMonth();
            }
            default -> throw new BadRequestException("period chỉ được nhận TODAY, WEEK hoặc MONTH");
        }
        List<String[]> rows = reportRows(from, to, branchId, normalizedReportType);
        byte[] content = normalizedFormat.equals("XLSX")
                ? createXlsx(rows)
                : createPdf(rows);
        String fileName = "bao-cao-urbanmart-" + selectedMonth + "."
                + normalizedFormat.toLowerCase(Locale.ROOT);
        String contentType = normalizedFormat.equals("XLSX")
                ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                : "application/pdf";
        return new ExportFile(content, fileName, contentType);
    }

    private AdminDashboardStatsResponse stats(
            LocalDate start,
            LocalDate end,
            LocalDate previousStart,
            LocalDate previousEnd,
            UUID branchId
    ) {
        AdminDashboardRepository.StatsRow aggregate = dashboardRepository.getStats(
                atStartOfDay(start), atStartOfDay(end),
                atStartOfDay(previousStart), atStartOfDay(previousEnd),
                branchId
        );
        BigDecimal target = targetForRange(
                start, end, dashboardRepository.getTargetGmv(branchId)
        );
        AdminDashboardRepository.RetentionRow retention = dashboardRepository.getRetention(
                atStartOfDay(start), atStartOfDay(end),
                atStartOfDay(previousStart), atStartOfDay(previousEnd),
                branchId
        );
        BigDecimal currentAov = average(aggregate.currentGmv(), aggregate.currentOrders());
        BigDecimal previousAov = average(aggregate.previousGmv(), aggregate.previousOrders());
        BigDecimal onTimeRate = aggregate.onTimeEligible() == 0
                ? null
                : percent(aggregate.onTimeOrders(), aggregate.onTimeEligible());
        BigDecimal retentionRate = retention.previousCustomers() == 0
                ? null
                : percent(retention.retainedCustomers(), retention.previousCustomers());

        return new AdminDashboardStatsResponse(
                aggregate.totalBranches(),
                aggregate.currentGmv(),
                percentageChange(aggregate.currentGmv(), aggregate.previousGmv()),
                target,
                ratio(aggregate.currentGmv(), target),
                aggregate.currentOrders(),
                percentageChange(aggregate.currentOrders(), aggregate.previousOrders()),
                onTimeRate,
                currentAov,
                percentageChange(currentAov, previousAov),
                currentAov.subtract(previousAov),
                dashboardRepository.countActiveCustomers(),
                retentionRate,
                null
        );
    }

    private List<String[]> reportRows(
            LocalDate from,
            LocalDate to,
            UUID branchId,
            String reportType
    ) {
        OffsetDateTime start = atStartOfDay(from);
        OffsetDateTime end = atStartOfDay(to.plusDays(1));
        long duration = java.time.temporal.ChronoUnit.DAYS.between(from, to.plusDays(1));
        LocalDate previousStart = from.minusDays(duration);
        LocalDate previousEnd = from;
        AdminDashboardStatsResponse statistics =
                stats(from, to.plusDays(1), previousStart, previousEnd, branchId);

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"UrbanMart dashboard report", from + " - " + to});
        rows.add(new String[]{"Metric", "Value"});
        rows.add(new String[]{"Branches", Long.toString(statistics.totalBranches())});
        rows.add(new String[]{"GMV", statistics.gmv().toPlainString()});
        rows.add(new String[]{"GMV growth (%)", text(statistics.gmvGrowthPercent())});
        rows.add(new String[]{"Target GMV", statistics.targetGmv().toPlainString()});
        rows.add(new String[]{"Target achievement (%)", text(statistics.targetAchievementPercent())});
        rows.add(new String[]{"Completed orders", Long.toString(statistics.totalOrders())});
        rows.add(new String[]{"Order growth (%)", text(statistics.orderGrowthPercent())});
        rows.add(new String[]{"On-time fulfillment (%)", text(statistics.onTimeFulfillmentRate())});
        rows.add(new String[]{"Average order value", statistics.aov().toPlainString()});
        rows.add(new String[]{"Active users", Long.toString(statistics.activeUsers())});
        rows.add(new String[]{"Retention (%)", text(statistics.retentionRate())});
        rows.add(new String[]{"VIP members", "N/A"});

        if ("DETAILED".equals(reportType)) {
            rows.add(new String[]{"", ""});
            rows.add(new String[]{"Top branches", "Revenue"});
            for (AdminDashboardTopBranchesResponse.BranchRevenue branch : topBranchRows(
                    start, end, atStartOfDay(previousStart), atStartOfDay(previousEnd),
                    branchId, 50
            )) {
                rows.add(new String[]{branch.branchName(), branch.revenue().toPlainString()});
            }
            rows.add(new String[]{"", ""});
            rows.add(new String[]{"Top categories", "Revenue"});
            for (AdminDashboardCategoryRevenueResponse.CategoryRevenue category :
                    categoryRevenueRows(start, end, branchId, 50)) {
                rows.add(new String[]{category.categoryName(), category.amount().toPlainString()});
            }
            rows.add(new String[]{"", ""});
            rows.add(new String[]{"Top products", "Quantity", "Revenue"});
            for (AdminDashboardRepository.TopProductRow product :
                    dashboardRepository.getTopProducts(
                            start, end, null, branchId, 50, 0
                    )) {
                rows.add(new String[]{
                        product.name(),
                        Long.toString(product.soldQuantity()),
                        product.revenue().toPlainString()
                });
            }
        }
        return rows;
    }

    private List<AdminDashboardCategoryRevenueResponse.CategoryRevenue> categoryRevenueRows(
            OffsetDateTime start,
            OffsetDateTime end,
            UUID branchId,
            int limit
    ) {
        BigDecimal total = dashboardRepository.getCategoryRevenueTotal(start, end, branchId);
        return dashboardRepository.getCategoryRevenue(start, end, branchId, limit)
                .stream()
                .map(row -> new AdminDashboardCategoryRevenueResponse.CategoryRevenue(
                        row.id(),
                        row.name(),
                        row.revenue(),
                        ratio(row.revenue(), total)
                ))
                .toList();
    }

    private List<AdminDashboardTopBranchesResponse.BranchRevenue> topBranchRows(
            OffsetDateTime start,
            OffsetDateTime end,
            OffsetDateTime previousStart,
            OffsetDateTime previousEnd,
            UUID branchId,
            int limit
    ) {
        List<AdminDashboardRepository.BranchRevenueRow> rows =
                dashboardRepository.getTopBranches(
                        start, end, previousStart, previousEnd, branchId, limit
                );
        List<AdminDashboardTopBranchesResponse.BranchRevenue> items =
                new ArrayList<>(rows.size());
        LocalDate startDate = start.atZoneSameInstant(BUSINESS_TIME_ZONE).toLocalDate();
        LocalDate endDate = end.atZoneSameInstant(BUSINESS_TIME_ZONE).toLocalDate();
        for (int index = 0; index < rows.size(); index++) {
            AdminDashboardRepository.BranchRevenueRow row = rows.get(index);
            BigDecimal target = targetForRange(startDate, endDate, row.targetRevenue());
            items.add(new AdminDashboardTopBranchesResponse.BranchRevenue(
                    index + 1,
                    row.id(),
                    row.name(),
                    shortAddress(row.address()),
                    row.revenue(),
                    ratio(row.revenue(), target),
                    percentageChange(row.revenue(), row.previousRevenue())
            ));
        }
        return items;
    }

    private static String shortAddress(String address) {
        if (address == null || address.isBlank()) {
            return address;
        }
        String[] parts = address.split(",");
        if (parts.length > 2) {
            return parts[parts.length - 2].trim() + ", " + parts[parts.length - 1].trim();
        }
        String normalized = address.trim().replaceAll("\\s+", " ");
        return normalized.length() <= 60
                ? normalized
                : normalized.substring(0, 57).stripTrailing() + "...";
    }

    private static byte[] createXlsx(List<String[]> rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Dashboard");
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Row row = sheet.createRow(rowIndex);
                String[] values = rows.get(rowIndex);
                for (int columnIndex = 0; columnIndex < values.length; columnIndex++) {
                    row.createCell(columnIndex).setCellValue(values[columnIndex]);
                }
            }
            for (int column = 0; column < 3; column++) {
                sheet.autoSizeColumn(column);
            }
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể tạo báo cáo Excel", exception);
        }
    }

    private static byte[] createPdf(List<String[]> rows) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDPageContentStream stream = null;
            float y = 750;
            for (String[] row : rows) {
                String line = String.join(" | ", row).trim();
                if (line.isEmpty()) {
                    y -= 12;
                    continue;
                }
                if (stream == null || y < 50) {
                    if (stream != null) {
                        stream.endText();
                        stream.close();
                    }
                    PDPage page = new PDPage();
                    document.addPage(page);
                    stream = new PDPageContentStream(document, page);
                    stream.beginText();
                    stream.setFont(font, 10);
                    stream.newLineAtOffset(40, 750);
                    y = 750;
                }
                String asciiLine = Normalizer.normalize(line, Normalizer.Form.NFD)
                        .replaceAll("\\p{M}", "")
                        .replaceAll("[^\\x20-\\x7E]", "?");
                stream.showText(asciiLine.length() > 110
                        ? asciiLine.substring(0, 107) + "..."
                        : asciiLine);
                stream.newLineAtOffset(0, -14);
                y -= 14;
            }
            if (stream != null) {
                stream.endText();
                stream.close();
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể tạo báo cáo PDF", exception);
        }
    }

    private static List<LocalDate> bucketDates(
            LocalDate from,
            LocalDate to,
            String granularity
    ) {
        List<LocalDate> dates = new ArrayList<>();
        LocalDate current = switch (granularity) {
            case "WEEK" -> from.with(DayOfWeek.MONDAY);
            case "MONTH" -> from.withDayOfMonth(1);
            default -> from;
        };
        while (!current.isAfter(to)) {
            dates.add(current);
            current = switch (granularity) {
                case "WEEK" -> current.plusWeeks(1);
                case "MONTH" -> current.plusMonths(1);
                default -> current.plusDays(1);
            };
        }
        return dates;
    }

    private static BigDecimal targetForBucket(
            BigDecimal monthlyTarget,
            LocalDate bucketDate,
            String granularity,
            LocalDate from,
            LocalDate to
    ) {
        LocalDate bucketEnd = switch (granularity) {
            case "WEEK" -> bucketDate.plusWeeks(1);
            case "MONTH" -> bucketDate.plusMonths(1);
            default -> bucketDate.plusDays(1);
        };
        LocalDate first = bucketDate.isBefore(from) ? from : bucketDate;
        LocalDate last = bucketEnd.isAfter(to.plusDays(1)) ? to.plusDays(1) : bucketEnd;
        BigDecimal result = ZERO;
        for (LocalDate day = first; day.isBefore(last); day = day.plusDays(1)) {
            result = result.add(monthlyTarget.divide(
                    BigDecimal.valueOf(YearMonth.from(day).lengthOfMonth()),
                    8,
                    RoundingMode.HALF_UP
            ));
        }
        return result.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal targetForRange(
            LocalDate start,
            LocalDate endExclusive,
            BigDecimal monthlyTarget
    ) {
        BigDecimal target = ZERO;
        for (LocalDate day = start; day.isBefore(endExclusive); day = day.plusDays(1)) {
            target = target.add(monthlyTarget.divide(
                    BigDecimal.valueOf(YearMonth.from(day).lengthOfMonth()),
                    8,
                    RoundingMode.HALF_UP
            ));
        }
        return target.setScale(2, RoundingMode.HALF_UP);
    }

    private static UUID parseCategoryId(String categoryId) {
        if (categoryId == null || categoryId.isBlank()
                || "ALL".equalsIgnoreCase(categoryId.trim())) {
            return null;
        }
        try {
            return UUID.fromString(categoryId.trim());
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("categoryId phải là ALL hoặc UUID hợp lệ");
        }
    }

    private static void validateLimit(int limit, int min, int max, String message) {
        if (limit < min || limit > max) {
            throw new BadRequestException(message);
        }
    }

    private static OffsetDateTime atStartOfDay(LocalDate date) {
        return date.atStartOfDay(BUSINESS_TIME_ZONE).toOffsetDateTime();
    }

    private static BigDecimal average(BigDecimal amount, long count) {
        return count == 0
                ? ZERO.setScale(2)
                : amount.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        return denominator.signum() == 0
                ? ZERO.setScale(1)
                : numerator.multiply(BigDecimal.valueOf(100))
                        .divide(denominator, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal percent(long numerator, long denominator) {
        return ratio(BigDecimal.valueOf(numerator), BigDecimal.valueOf(denominator));
    }

    private static BigDecimal percentageChange(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous.abs(), 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal percentageChange(long current, long previous) {
        return percentageChange(BigDecimal.valueOf(current), BigDecimal.valueOf(previous));
    }

    private static String text(BigDecimal value) {
        return value == null ? "N/A" : value.toPlainString();
    }

    public record ExportFile(byte[] content, String fileName, String contentType) {
    }
}
