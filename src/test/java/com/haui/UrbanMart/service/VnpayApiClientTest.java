package com.haui.UrbanMart.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class VnpayApiClientTest {

    @Test
    void createsClientWithoutSpringRestClientBuilderBean() {
        assertNotNull(new VnpayApiClient());
    }
}
