package com.haui.UrbanMart.service;

import com.haui.UrbanMart.security.GoogleIdentityProfile;
import lombok.SneakyThrows;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class GoogleOnboardingStore {

    private static final Duration TTL = Duration.ofMinutes(10);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @SneakyThrows
    public String create(GoogleIdentityProfile profile) {
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        PendingGoogleRegistration pending = new PendingGoogleRegistration(
                profile.subject(),
                profile.email(),
                profile.fullName()
        );
        redisTemplate.opsForValue().set(
                key(token),
                objectMapper.writeValueAsString(pending),
                TTL
        );
        return token;
    }

    @SneakyThrows
    public PendingGoogleRegistration get(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String json = redisTemplate.opsForValue().get(key(token));
        return json == null ? null : objectMapper.readValue(json, PendingGoogleRegistration.class);
    }

    public void delete(String token) {
        redisTemplate.delete(key(token));
    }

    private String key(String token) {
        return "auth:google-onboarding:" + sha256(token);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record PendingGoogleRegistration(
            String subject,
            String email,
            String fullName
    ) {
    }
}
