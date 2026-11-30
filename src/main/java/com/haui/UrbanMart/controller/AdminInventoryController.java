package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.response.BranchInventoryProductResponse;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.InventoryDecreaseResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.service.AdminInventoryAdjustmentService;
import com.haui.UrbanMart.service.BranchInventoryService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/inventory")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class AdminInventoryController {

    private final BranchInventoryService branchInventoryService;
    private final AdminInventoryAdjustmentService adminInventoryAdjustmentService;

    @GetMapping("/by-branch")
    public ApiResponse<PageResponse<BranchInventoryProductResponse>> getInventoryByBranch(
            @RequestParam UUID branchId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Số trang phải từ 0 trở lên và kích thước trang phải từ 1 đến 100"
            );
        }
        return ApiResponse.success(
                "Lấy danh sách tồn kho thành công",
                PageResponse.from(branchInventoryService.searchAdminInventory(
                                branchId,
                                categoryId,
                                keyword,
                                PageRequest.of(page, size)
                        ))
        );
    }

    @GetMapping("/adjustments")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PageResponse<InventoryDecreaseResponse>> getInventoryDecreases(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Số trang phải từ 0 trở lên và kích thước trang phải từ 1 đến 100"
            );
        }
        return ApiResponse.success(
                "Lấy lịch sử giảm tồn kho thành công",
                adminInventoryAdjustmentService.getDecreases(
                        branchId,
                        productId,
                        reason,
                        from,
                        to,
                        PageRequest.of(
                                page,
                                size,
                                Sort.by(
                                        Sort.Order.desc("createdAt"),
                                        Sort.Order.desc("id")
                                )
                        )
                )
        );
    }
}
