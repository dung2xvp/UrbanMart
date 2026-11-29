package com.haui.UrbanMart.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class PaymentInitResponse {
    private String paymentUrl;
    private String txnRef;
    private java.math.BigDecimal amount;
    private String expiresAt;
}
