package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.OrderCancellationMonitorResponse;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.service.AdminOrderCancellationService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderCancellationController {

    private static final DateTimeFormatter MONTH_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM");

    private final AdminOrderCancellationService adminOrderCancellationService;

    @GetMapping("/cancellation-monitor")
    public ApiResponse<OrderCancellationMonitorResponse> getCancellationMonitor(
            @RequestParam(required = false) String month,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Số trang phải từ 0 trở lên và kích thước trang phải từ 1 đến 100"
            );
        }
        return ApiResponse.success(
                "Lấy danh sách khách hàng cần rà soát hủy đơn thành công",
                adminOrderCancellationService.getCancellationMonitor(
                        parseMonth(month),
                        PageRequest.of(page, size, Sort.unsorted())
                )
        );
    }

    private YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return null;
        }
        try {
            return YearMonth.parse(month, MONTH_FORMAT);
        } catch (DateTimeParseException exception) {
            throw new BadRequestException("Tháng phải có định dạng yyyy-MM");
        }
    }
}
