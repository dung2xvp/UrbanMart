package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.BranchHourlyRevenueResponse;
import com.haui.UrbanMart.dto.response.BranchOrdersTodayResponse;
import com.haui.UrbanMart.dto.response.BranchRevenueTodayResponse;
import com.haui.UrbanMart.dto.response.BranchTopSellingProductResponse;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.BranchDashboardService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/branch/dashboard")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('BRANCH')")
public class BranchDashboardController {

    private final BranchDashboardService branchDashboardService;

    @GetMapping("/revenue-today")
    public ApiResponse<BranchRevenueTodayResponse> getRevenueToday(
            @RequestParam(required = false) UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy doanh thu hôm nay thành công",
                branchDashboardService.getRevenueToday(currentUser.getId(), branchId)
        );
    }

    @GetMapping("/hourly-revenue")
    public ApiResponse<BranchHourlyRevenueResponse> getHourlyRevenue(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) LocalDate date,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy dữ liệu doanh thu theo giờ thành công",
                branchDashboardService.getHourlyRevenue(
                        currentUser.getId(), branchId, date
                )
        );
    }

    @GetMapping("/orders-today")
    public ApiResponse<BranchOrdersTodayResponse> getOrdersToday(
            @RequestParam(required = false) UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy thống kê đơn hàng hôm nay thành công",
                branchDashboardService.getOrdersToday(currentUser.getId(), branchId)
        );
    }

    @GetMapping("/top-selling-products")
    public ApiResponse<List<BranchTopSellingProductResponse>> getTopSellingProducts(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(defaultValue = "TODAY") String period,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        if (limit != 5 && limit != 10) {
            throw new BadRequestException("limit chỉ được nhận giá trị 5 hoặc 10");
        }
        String normalizedPeriod = period.toUpperCase(Locale.ROOT);
        if (!List.of("TODAY", "WEEK", "MONTH").contains(normalizedPeriod)) {
            throw new BadRequestException("period chỉ được nhận TODAY, WEEK hoặc MONTH");
        }
        return ApiResponse.success(
                "Lấy danh sách sản phẩm bán chạy thành công",
                branchDashboardService.getTopSellingProducts(
                        currentUser.getId(), branchId, limit, normalizedPeriod
                )
        );
    }
}
