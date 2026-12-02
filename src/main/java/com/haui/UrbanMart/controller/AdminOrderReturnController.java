package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.request.CompleteOrderReturnRefundRequest;
import com.haui.UrbanMart.dto.request.OrderReturnDecisionRequest;
import com.haui.UrbanMart.dto.request.OrderReturnRejectionRequest;
import com.haui.UrbanMart.dto.request.ReceiveOrderReturnRequest;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.OrderReturnResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.entity.OrderReturnStatus;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.OrderReturnService;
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
@RequestMapping("/api/admin/returns")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderReturnController {

    private final OrderReturnService orderReturnService;

    @GetMapping
    public ApiResponse<PageResponse<OrderReturnResponse>> getReturns(
            @RequestParam(required = false) OrderReturnStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Số trang phải từ 0 trở lên và kích thước trang phải từ 1 đến 100"
            );
        }
        return ApiResponse.success(
                "Lấy danh sách yêu cầu trả hàng thành công",
                orderReturnService.getAdminReturns(
                        status,
                        PageRequest.of(
                                page,
                                size,
                                Sort.by(Sort.Direction.ASC, "createdAt")
                        )
                )
        );
    }

    @GetMapping("/{returnId}")
    public ApiResponse<OrderReturnResponse> getReturn(
            @PathVariable UUID returnId
    ) {
        return ApiResponse.success(
                "Lấy chi tiết yêu cầu trả hàng thành công",
                orderReturnService.getAdminReturn(returnId)
        );
    }

    @PatchMapping("/{returnId}/approve")
    public ApiResponse<OrderReturnResponse> approve(
            @PathVariable UUID returnId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody OrderReturnDecisionRequest decision
    ) {
        return ApiResponse.success(
                "Duyệt yêu cầu trả hàng thành công",
                orderReturnService.approve(returnId, currentUser.getId(), decision)
        );
    }

    @PatchMapping("/{returnId}/reject")
    public ApiResponse<OrderReturnResponse> reject(
            @PathVariable UUID returnId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody OrderReturnRejectionRequest decision
    ) {
        return ApiResponse.success(
                "Từ chối yêu cầu trả hàng thành công",
                orderReturnService.reject(returnId, currentUser.getId(), decision)
        );
    }

    @PatchMapping("/{returnId}/receive")
    public ApiResponse<OrderReturnResponse> receive(
            @PathVariable UUID returnId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody ReceiveOrderReturnRequest receipt
    ) {
        return ApiResponse.success(
                "Đã ghi nhận hàng trả và chuyển sang chờ hoàn tiền",
                orderReturnService.receive(returnId, currentUser.getId(), receipt)
        );
    }

    @PatchMapping("/{returnId}/complete-refund")
    public ApiResponse<OrderReturnResponse> completeRefund(
            @PathVariable UUID returnId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody(required = false) CompleteOrderReturnRefundRequest request
    ) {
        OrderReturnResponse result = orderReturnService.completeRefund(
                returnId,
                currentUser.getId(),
                request
        );
        return ApiResponse.success(
                result.status() == OrderReturnStatus.REFUNDED
                        ? "Hoàn tiền thành công"
                        : "VNPAY chưa xác nhận hoàn tiền; yêu cầu vẫn đang chờ xử lý",
                result
        );
    }
}
