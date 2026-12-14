package com.haui.UrbanMart.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigCorsTest {

    @Test
    void corsAllowsNgrokSkipBrowserWarningHeader() {
        SecurityConfig securityConfig = new SecurityConfig(null, null, null);
        CorsConfigurationSource source = securityConfig.corsConfigurationSource();

        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/categories");
        CorsConfiguration config = source.getCorsConfiguration(request);

        assertNotNull(config);
        List<String> allowed = config.checkHeaders(List.of("Authorization", "Content-Type", "ngrok-skip-browser-warning"));
        assertNotNull(allowed);
        assertTrue(allowed.stream().anyMatch(h -> h.equalsIgnoreCase("ngrok-skip-browser-warning")));
    }
}
