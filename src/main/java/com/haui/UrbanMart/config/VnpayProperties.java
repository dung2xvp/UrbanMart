package com.haui.UrbanMart.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "vnpay")
@Getter
@Setter
public class VnpayProperties {
    private String tmnCode;
    private String hashSecret;
    private String payUrl;
    private String apiUrl;
    private String apiIpAddr;
    private String returnUrl;
    private String ipnUrl;
    private String version = "2.1.0";
    private String commandPay = "pay";
    private String orderType = "other";
    private int expireMinutes = 15;
}
