package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.request.CreateOrderReturnRequest;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.OrderReturnResponse;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.OrderReturnService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders/{orderId}/returns")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('CUSTOMER')")
public class OrderReturnController {

    private final OrderReturnService orderReturnService;

    @PostMapping
    public ApiResponse<OrderReturnResponse> create(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable UUID orderId,
            @Valid @RequestBody CreateOrderReturnRequest request
    ) {
        return ApiResponse.success(
                "Đã gửi yêu cầu trả hàng",
                orderReturnService.create(currentUser.getId(), orderId, request)
        );
    }

    @GetMapping
    public ApiResponse<List<OrderReturnResponse>> getMyReturns(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable UUID orderId
    ) {
        return ApiResponse.success(
                "Lấy danh sách yêu cầu trả hàng thành công",
                orderReturnService.getCustomerReturns(currentUser.getId(), orderId)
        );
    }
}
