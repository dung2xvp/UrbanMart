package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.request.VnpayRequest;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.PaymentInitResponse;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.VnpayService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.util.Map;

@RestController
@RequestMapping("/api/vnpay")
@RequiredArgsConstructor
public class VnpayController {

    private final VnpayService vnpayService;

    @PostMapping
    public ApiResponse<PaymentInitResponse> createPayment(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody VnpayRequest paymentRequest,
            HttpServletRequest request
    ) {
        VnpayService.PaymentInit payment = vnpayService.createPayment(
                paymentRequest.getOrderId(),
                currentUser.getId(),
                resolveClientIp(request)
        );
        return ApiResponse.success(
                "Tạo giao dịch VNPAY thành công",
                new PaymentInitResponse(
                        payment.paymentUrl(),
                        payment.txnRef(),
                        payment.amount(),
                        payment.expiresAt().toString()
                )
        );
    }

    @GetMapping("/return")
    public ApiResponse<VnpayService.PaymentReturn> returnPayment(
            @RequestParam Map<String, String> params
    ) {
        VnpayService.PaymentReturn result = vnpayService.handlePaymentReturn(params);
        return ApiResponse.success(
                result.validSignature()
                        ? (result.succeeded() ? "Thanh toán thành công" : "Thanh toán chưa thành công")
                        : "Chữ ký thanh toán không hợp lệ",
                result
        );
    }

    @PostMapping("/ipn")
    public ResponseEntity<Map<String, String>> ipn(
            @RequestParam Map<String, String> params
    ) {
        return ResponseEntity.ok(vnpayService.handleIpn(params));
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank()
                ? request.getRemoteAddr()
                : forwarded;
    }
}
