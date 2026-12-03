package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.response.AdminDashboardCategoryRevenueResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardRevenueChartResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardStatsResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardTopBranchesResponse;
import com.haui.UrbanMart.dto.response.AdminDashboardTopProductResponse;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.service.AdminDashboardService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    @GetMapping("/stats")
    public ApiResponse<AdminDashboardStatsResponse> getStats() {
        return ApiResponse.success(
                "Lấy thống kê tổng quan thành công",
                dashboardService.getStats()
        );
    }

    @GetMapping("/revenue-chart")
    public ApiResponse<AdminDashboardRevenueChartResponse> getRevenueChart(
            @RequestParam(defaultValue = "DAY") String granularity,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) UUID branchId
    ) {
        return ApiResponse.success(
                "Lấy dữ liệu biểu đồ doanh thu thành công",
                dashboardService.getRevenueChart(granularity, fromDate, toDate, branchId)
        );
    }

    @GetMapping("/category-revenue")
    public ApiResponse<AdminDashboardCategoryRevenueResponse> getCategoryRevenue(
            @RequestParam(defaultValue = "4") int limit,
            @RequestParam(required = false) String month,
            @RequestParam(required = false) UUID branchId
    ) {
        return ApiResponse.success(
                "Lấy doanh thu theo danh mục thành công",
                dashboardService.getCategoryRevenue(limit, parseMonth(month), branchId)
        );
    }

    @GetMapping("/top-branches")
    public ApiResponse<AdminDashboardTopBranchesResponse> getTopBranches(
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(required = false) String month,
            @RequestParam(required = false) UUID branchId
    ) {
        return ApiResponse.success(
                "Lấy xếp hạng chi nhánh thành công",
                dashboardService.getTopBranches(limit, parseMonth(month), branchId)
        );
    }

    @GetMapping("/top-products")
    public ApiResponse<PageResponse<AdminDashboardTopProductResponse>> getTopProducts(
            @RequestParam(required = false) String categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) String month,
            @RequestParam(required = false) UUID branchId
    ) {
        return ApiResponse.success(
                "Lấy danh sách mặt hàng bán chạy thành công",
                dashboardService.getTopProducts(
                        categoryId, page, size, parseMonth(month), branchId
                )
        );
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(defaultValue = "XLSX") String format,
            @RequestParam(defaultValue = "SUMMARY") String reportType,
            @RequestParam(defaultValue = "MONTH") String period,
            @RequestParam(required = false) String month,
            @RequestParam(required = false) UUID branchId
    ) {
        AdminDashboardService.ExportFile file = dashboardService.export(
                format, reportType, period, parseMonth(month), branchId
        );
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(file.content());
    }

    private static YearMonth parseMonth(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return YearMonth.parse(value);
        } catch (RuntimeException exception) {
            throw new BadRequestException("month phải có định dạng YYYY-MM");
        }
    }
}
