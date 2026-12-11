package com.haui.UrbanMart.controller;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.request.ChatRequest;
import com.haui.UrbanMart.dto.response.ApiResponse;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.dto.response.ChatSessionSummaryResponse;
import com.haui.UrbanMart.entity.UserRole;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.FeatureNotImplementedException;
import com.haui.UrbanMart.security.CustomUserDetails;
import com.haui.UrbanMart.service.AiRateLimitService;
import com.haui.UrbanMart.service.ChatAssistantService;
import com.haui.UrbanMart.service.chat.ChatHistoryService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private static final Pattern SESSION_ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,100}");

    private final ChatAssistantService chatAssistantService;
    private final ChatHistoryService chatHistoryService;
    private final AiRateLimitService rateLimitService;

    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/send-message")
    public ApiResponse<ChatMessageResponse> sendMessage(
            @Valid @RequestBody ChatRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        if (request.mode() == ChatMode.STAFF) {
            throw new FeatureNotImplementedException(
                    "Chat với nhân viên chi nhánh chưa được hỗ trợ"
            );
        }
        requireCustomer(currentUser);
        rateLimitService.checkChatMessageLimit(currentUser.getId());
        return ApiResponse.success(
                "Phản hồi từ AI thành công",
                chatAssistantService.send(currentUser.getId(), request)
        );
    }

    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/sessions")
    public ApiResponse<List<ChatSessionSummaryResponse>> listSessions(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        requireCustomer(currentUser);
        return ApiResponse.success(
                "Lấy danh sách phiên chat thành công",
                chatHistoryService.listSessions(currentUser.getId())
        );
    }

    @SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/sessions/{sessionId}/messages")
    public ApiResponse<List<ChatMessageResponse>> getSessionMessages(
            @PathVariable String sessionId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        requireCustomer(currentUser);
        if (sessionId == null || !SESSION_ID_PATTERN.matcher(sessionId).matches()) {
            throw new BadRequestException("sessionId không hợp lệ");
        }
        return ApiResponse.success(
                "Lấy lịch sử hội thoại thành công",
                chatHistoryService.getSessionMessages(currentUser.getId(), sessionId)
        );
    }

    private static void requireCustomer(CustomUserDetails currentUser) {
        if (currentUser.getUser().getRole() != UserRole.CUSTOMER) {
            throw new AccessDeniedException("Chỉ khách hàng mới được sử dụng chat AI");
        }
    }
}
