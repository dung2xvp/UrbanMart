package com.haui.UrbanMart.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class GoogleLoginResponse {
    private String action;
    private String onboardingToken;
    private String email;
    private String fullName;
    private String accessToken;
    private UserResponse user;
}
