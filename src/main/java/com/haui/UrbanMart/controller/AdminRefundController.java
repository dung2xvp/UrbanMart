package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.request.CompleteRefundRequest;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.OrderRefundResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.AdminRefundService;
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
@RequestMapping("/api/admin/refunds")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AdminRefundController {

    private final AdminRefundService adminRefundService;

    @GetMapping
    public ApiResponse<PageResponse<OrderRefundResponse>> getPendingRefunds(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException(
                    "Số trang phải từ 0 trở lên và kích thước trang phải từ 1 đến 100"
            );
        }
        return ApiResponse.success(
                "Lấy danh sách yêu cầu hoàn tiền thành công",
                adminRefundService.getPendingRefunds(
                        PageRequest.of(
                                page,
                                size,
                                Sort.by(Sort.Direction.ASC, "cancelledAt")
                        )
                )
        );
    }

    @PatchMapping("/{orderId}/complete")
    public ApiResponse<OrderRefundResponse> completeRefund(
            @PathVariable UUID orderId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody CompleteRefundRequest request
    ) {
        return ApiResponse.success(
                "Xác nhận hoàn tiền thành công",
                adminRefundService.completeRefund(
                        orderId,
                        currentUser.getId(),
                        request
                )
        );
    }
}
