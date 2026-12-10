package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.request.*;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.LoginResponse;
import com.haui.UrbanMart.dto.response.GoogleLoginResponse;
import com.haui.UrbanMart.dto.response.UserResponse;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.AuthService;
import com.haui.UrbanMart.service.GoogleAuthService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping ("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final GoogleAuthService googleAuthService;

    @PostMapping ("/register")
    public ApiResponse<Void> register (@Valid @RequestBody UserCreationRequest request) {
        authService.register(request);
        return ApiResponse.success("Đã gửi OTP đến email " + request.getEmail(), null);
    }

    @PostMapping ("/resend-otp")
    public ApiResponse<Void> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        authService.resendOtp(request.getEmail());
        return ApiResponse.success("Da gui lai OTP", null);
    }

    @PostMapping ("/verify-otp")
    public ApiResponse<UserResponse> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        UserResponse response = authService.verifyRegisterOtp(request);
        return ApiResponse.success("Dang ky thanh cong!", response);
    }

    @PostMapping ("/login")
    public ApiResponse<LoginResponse> login(
            @Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);

        return ApiResponse.success(
                "Đăng nhập thành công",
                response
        );
    }

    @PostMapping("/google")
    public ApiResponse<GoogleLoginResponse> googleLogin(
            @Valid @RequestBody GoogleLoginRequest request) {
        return ApiResponse.success(
                "Xử lý đăng nhập Google thành công",
                googleAuthService.login(request.getIdToken())
        );
    }

    @PostMapping("/google/profile/complete")
    public ApiResponse<LoginResponse> completeGoogleProfile(
            @Valid @RequestBody GoogleProfileCompletionRequest request) {
        return ApiResponse.success(
                "Hoàn tất hồ sơ và đăng nhập thành công",
                googleAuthService.completeProfile(request)
        );
    }

    @PostMapping("/google/link")
    public ApiResponse<Void> linkGoogleAccount(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody GoogleLoginRequest request) {
        googleAuthService.linkToExistingAccount(currentUser.getId(), request.getIdToken());
        return ApiResponse.success("Đã liên kết tài khoản Google", null);
    }

    @PostMapping ("/forgot-password")
    public ApiResponse<Void> forgotPassword (
            @Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ApiResponse.success(
                "OTP đặt lại mật khẩu đã được gửi đến email đã đăng ký",
                null
        );
    }

    @PostMapping ("/reset-password")
    public ApiResponse<Void> resetPassword (
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.success(
                "Đã đặt lại mật khẩu",
                null
        );
    }

    @SecurityRequirement(name = "bearerAuth")
    @PatchMapping ("/change-password")
    public ApiResponse<Void> changePassword (
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(currentUser.getId(), request);
        return ApiResponse.success(
                "Đổi mật khẩu thành công!",
                null
        );
    }

}
