package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.request.BranchInventoryLotRequest;
import com.haui.UrbanMart.dto.request.BranchInventoryWriteRequest;
import com.haui.UrbanMart.dto.request.CreateStockRequestRequest;
import com.haui.UrbanMart.dto.request.UpdateBranchInventoryLotExpiryRequest;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.BranchInventoryByCategoryResponse;
import com.haui.UrbanMart.dto.response.BranchInventoryCategoryReportResponse;
import com.haui.UrbanMart.dto.response.BranchInventoryLotResponse;
import com.haui.UrbanMart.dto.response.BranchInventoryProductResponse;
import com.haui.UrbanMart.dto.response.BranchInventoryReportResponse;
import com.haui.UrbanMart.dto.response.BranchInventoryResponse;
import com.haui.UrbanMart.dto.response.BranchRestockSuggestionResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.dto.response.StockRequestResponse;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.BranchInventoryService;
import com.haui.UrbanMart.service.BranchRestockSuggestionService;
import com.haui.UrbanMart.service.StockRequestService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/branches")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('BRANCH')")
public class BranchInventoryController {

    private final BranchInventoryService branchInventoryService;
    private final StockRequestService stockRequestService;
    private final BranchRestockSuggestionService restockSuggestionService;

    @GetMapping("/{branchId}/inventory/restock-suggestions")
    public ApiResponse<BranchRestockSuggestionResponse> getRestockSuggestions(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy đề xuất nhập hàng thành công",
                restockSuggestionService.getSuggestions(branchId, currentUser.getId())
        );
    }

    @GetMapping("/{branchId}/inventory/search")
    public ApiResponse<PageResponse<BranchInventoryProductResponse>> searchOwnInventory(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (keyword.isBlank()) {
            throw new BadRequestException("Từ khóa tìm kiếm không được để trống");
        }
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Số trang phải từ 0 trở lên và kích thước trang phải từ 1 đến 100"
            );
        }
        return ApiResponse.success(
                "Tìm kiếm sản phẩm thành công",
                PageResponse.from(branchInventoryService.searchOwnInventory(
                        branchId,
                        currentUser.getId(),
                        keyword,
                        PageRequest.of(page, size)
                ))
        );
    }

    @GetMapping("/{branchId}/inventory/summary")
    public ApiResponse<BranchInventoryReportResponse> getOwnInventorySummary(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy báo cáo tồn kho chi nhánh thành công",
                branchInventoryService.getOwnInventoryReport(branchId, currentUser.getId())
        );
    }

    @GetMapping("/{branchId}/inventory/categories")
    public ApiResponse<List<BranchInventoryCategoryReportResponse>> getOwnInventoryCategoryReport(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy báo cáo tồn kho theo danh mục thành công",
                branchInventoryService.getOwnInventoryCategoryReport(
                        branchId, currentUser.getId()
                )
        );
    }

    @GetMapping("/{branchId}/inventory/by-categories")
    public ApiResponse<BranchInventoryByCategoryResponse> getOwnInventoryByCategories(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy tồn kho theo danh mục chi nhánh thành công",
                branchInventoryService.getOwnInventoryByCategories(
                        branchId,
                        currentUser.getId()
                )
        );
    }

    @PutMapping("/{branchId}/inventory")
    public ApiResponse<BranchInventoryResponse> setOwnStock(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody BranchInventoryWriteRequest request
    ) {
        return ApiResponse.success(
                "Cập nhật tồn kho thành công",
                branchInventoryService.setBranchStock(
                        branchId,
                        currentUser.getId(),
                        request
                )
        );
    }

    @PostMapping("/{branchId}/inventory/lots")
    public ApiResponse<BranchInventoryLotResponse> receiveInventoryLot(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody BranchInventoryLotRequest request
    ) {
        return ApiResponse.success(
                "Ghi nhận nhận hàng thành công",
                stockRequestService.receive(
                        branchId, currentUser.getId(), request
                )
        );
    }

    @PostMapping("/{branchId}/inventory-requests")
    public ApiResponse<StockRequestResponse> createStockRequest(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CreateStockRequestRequest request
    ) {
        return ApiResponse.success(
                "Gửi yêu cầu nhập hàng thành công",
                stockRequestService.createForBranch(branchId, currentUser.getId(), request)
        );
    }

    @GetMapping("/{branchId}/inventory-requests")
    public ApiResponse<PageResponse<StockRequestResponse>> getStockRequests(
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Số trang phải từ 0 trở lên và kích thước trang phải từ 1 đến 100"
            );
        }
        return ApiResponse.success(
                "Lấy danh sách yêu cầu nhập hàng thành công",
                stockRequestService.getBranchRequests(
                        branchId,
                        currentUser.getId(),
                        PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
                )
        );
    }

    @GetMapping("/{branchId}/inventory-requests/{requestId}")
    public ApiResponse<StockRequestResponse> getStockRequest(
            @PathVariable UUID branchId,
            @PathVariable UUID requestId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy chi tiết yêu cầu nhập hàng thành công",
                stockRequestService.getBranchRequest(
                        branchId, currentUser.getId(), requestId
                )
        );
    }

    @DeleteMapping("/{branchId}/inventory-requests/{requestId}")
    public ApiResponse<StockRequestResponse> cancelStockRequest(
            @PathVariable UUID branchId,
            @PathVariable UUID requestId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Hủy yêu cầu nhập hàng thành công",
                stockRequestService.cancel(branchId, currentUser.getId(), requestId)
        );
    }

    @GetMapping("/{branchId}/inventory/{productId}/lots")
    public ApiResponse<List<BranchInventoryLotResponse>> getOwnInventoryLots(
            @PathVariable UUID branchId,
            @PathVariable UUID productId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ApiResponse.success(
                "Lấy danh sách lô tồn kho thành công",
                branchInventoryService.getOwnLots(
                        branchId, currentUser.getId(), productId
                )
        );
    }

    @PatchMapping("/{branchId}/inventory/lots/{lotId}")
    public ApiResponse<BranchInventoryLotResponse> updateOwnLotExpiry(
            @PathVariable UUID branchId,
            @PathVariable UUID lotId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UpdateBranchInventoryLotExpiryRequest request
    ) {
        return ApiResponse.success(
                "Cập nhật ngày hết hạn lô hàng thành công",
                branchInventoryService.updateOwnLotExpiry(
                        branchId, currentUser.getId(), lotId, request
                )
        );
    }
}
