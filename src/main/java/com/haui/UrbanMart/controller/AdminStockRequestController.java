package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.request.StockRequestApprovalRequest;
import com.haui.UrbanMart.dto.request.StockRequestClosureRequest;
import com.haui.UrbanMart.dto.request.StockRequestRejectionRequest;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.dto.response.StockRequestResponse;
import com.haui.UrbanMart.entity.StockRequestStatus;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.StockRequestService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/inventory-requests")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStockRequestController {

    private final StockRequestService stockRequestService;

    @GetMapping
    public ApiResponse<PageResponse<StockRequestResponse>> getRequests(
            @RequestParam(required = false) StockRequestStatus status,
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
                stockRequestService.getAdminRequests(
                        status,
                        PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
                )
        );
    }

    @GetMapping("/{requestId}")
    public ApiResponse<StockRequestResponse> getRequest(
            @PathVariable UUID requestId
    ) {
        return ApiResponse.success(
                "Lấy chi tiết yêu cầu nhập hàng thành công",
                stockRequestService.getAdminRequest(requestId)
        );
    }

    @PatchMapping("/{requestId}/approve")
    public ApiResponse<StockRequestResponse> approve(
            @PathVariable UUID requestId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody StockRequestApprovalRequest decision
    ) {
        return ApiResponse.success(
                "Duyệt yêu cầu nhập hàng thành công",
                stockRequestService.approve(requestId, currentUser.getId(), decision)
        );
    }

    @PatchMapping("/{requestId}/reject")
    public ApiResponse<StockRequestResponse> reject(
            @PathVariable UUID requestId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody StockRequestRejectionRequest decision
    ) {
        return ApiResponse.success(
                "Từ chối yêu cầu nhập hàng thành công",
                stockRequestService.reject(requestId, currentUser.getId(), decision)
        );
    }

    @PatchMapping("/{requestId}/close")
    public ApiResponse<StockRequestResponse> close(
            @PathVariable UUID requestId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody StockRequestClosureRequest decision
    ) {
        return ApiResponse.success(
                "Đóng yêu cầu nhập hàng thành công",
                stockRequestService.close(requestId, currentUser.getId(), decision)
        );
    }
}
