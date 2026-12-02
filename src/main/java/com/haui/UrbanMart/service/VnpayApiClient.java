package com.haui.UrbanMart.service;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class VnpayApiClient {

    private static final ParameterizedTypeReference<Map<String, Object>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public VnpayApiClient(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    public Map<String, Object> postTransaction(
            String apiUrl,
            Map<String, String> request
    ) {
        Map<String, Object> response = restClient.post()
                .uri(apiUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(RESPONSE_TYPE);
        if (response == null) {
            throw new org.springframework.web.client.RestClientException(
                    "VNPAY trả về phản hồi rỗng"
            );
        }
        return response;
    }
}
