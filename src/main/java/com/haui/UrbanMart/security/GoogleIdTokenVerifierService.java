package com.haui.UrbanMart.security;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.haui.UrbanMart.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

@Component
public class GoogleIdTokenVerifierService implements GoogleIdentityTokenVerifier {

    private final String clientId;
    private final GoogleIdTokenVerifier verifier;

    public GoogleIdTokenVerifierService(@Value("${app.auth.google.client-id:}") String clientId) {
        this.clientId = clientId;
        this.verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(),
                GsonFactory.getDefaultInstance()
        ).setAudience(Collections.singleton(clientId)).build();
    }

    @Override
    public GoogleIdentityProfile verify(String idToken) {
        if (clientId.isBlank()) {
            throw new IllegalStateException("Google OAuth client ID chưa được cấu hình");
        }

        try {
            GoogleIdToken verifiedToken = verifier.verify(idToken);
            if (verifiedToken == null) {
                throw new BadRequestException("Google ID token không hợp lệ hoặc đã hết hạn");
            }

            GoogleIdToken.Payload payload = verifiedToken.getPayload();
            if (!Boolean.TRUE.equals(payload.getEmailVerified())
                    || payload.getSubject() == null
                    || payload.getSubject().isBlank()
                    || payload.getEmail() == null
                    || payload.getEmail().isBlank()) {
                throw new BadRequestException("Tài khoản Google chưa xác minh email");
            }

            String fullName = payload.get("name") instanceof String name && !name.isBlank()
                    ? name
                    : payload.getEmail();
            if (payload.getSubject().length() > 255
                    || payload.getEmail().length() > 150
                    || fullName.length() > 150) {
                throw new BadRequestException("Thông tin tài khoản Google vượt quá độ dài cho phép");
            }
            return new GoogleIdentityProfile(
                    payload.getSubject(),
                    payload.getEmail().trim().toLowerCase(java.util.Locale.ROOT),
                    fullName
            );
        } catch (IOException | GeneralSecurityException exception) {
            throw new IllegalStateException("Không thể xác minh Google ID token", exception);
        }
    }
}
