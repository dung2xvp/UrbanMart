package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.GoogleProfileCompletionRequest;
import com.haui.UrbanMart.dto.response.GoogleLoginResponse;
import com.haui.UrbanMart.dto.response.LoginResponse;
import com.haui.UrbanMart.dto.response.UserResponse;
import com.haui.UrbanMart.entity.User;
import com.haui.UrbanMart.entity.UserIdentity;
import com.haui.UrbanMart.entity.UserRole;
import com.haui.UrbanMart.entity.UserStatus;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.repository.UserIdentityRepository;
import com.haui.UrbanMart.repository.UserRepository;
import com.haui.UrbanMart.security.GoogleIdentityProfile;
import com.haui.UrbanMart.security.GoogleIdentityTokenVerifier;
import com.haui.UrbanMart.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GoogleAuthService {

    private static final String GOOGLE_PROVIDER = "GOOGLE";

    private final GoogleIdentityTokenVerifier tokenVerifier;
    private final UserRepository userRepository;
    private final UserIdentityRepository identityRepository;
    private final GoogleOnboardingStore onboardingStore;
    private final JwtUtil jwtUtil;

    @Transactional(readOnly = true)
    public GoogleLoginResponse login(String idToken) {
        GoogleIdentityProfile googleProfile = tokenVerifier.verify(idToken);

        UserIdentity identity = identityRepository
                .findByProviderAndProviderSubject(GOOGLE_PROVIDER, googleProfile.subject())
                .orElse(null);
        if (identity != null) {
            User user = identity.getUser();
            validateCanLogin(user);
            return new GoogleLoginResponse(
                    "LOGIN",
                    null,
                    user.getEmail(),
                    user.getFullName(),
                    jwtUtil.generateToken(user.getId(), user.getRole().name()),
                    UserResponse.from(user)
            );
        }

        if (userRepository.findByEmailIgnoreCase(googleProfile.email()).isPresent()) {
            return new GoogleLoginResponse(
                    "LINK_ACCOUNT",
                    null,
                    googleProfile.email(),
                    googleProfile.fullName(),
                    null,
                    null
            );
        }

        String onboardingToken = onboardingStore.create(googleProfile);
        return new GoogleLoginResponse(
                "COMPLETE_PROFILE",
                onboardingToken,
                googleProfile.email(),
                googleProfile.fullName(),
                null,
                null
        );
    }

    @Transactional
    public LoginResponse completeProfile(GoogleProfileCompletionRequest request) {
        GoogleOnboardingStore.PendingGoogleRegistration pending = getPending(request.getOnboardingToken());
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new ConflictException("Số điện thoại này đã được đăng ký");
        }
        if (userRepository.existsByEmailIgnoreCase(pending.email())) {
            throw new ConflictException(
                    "Email đã được sử dụng. Hãy đăng nhập tài khoản hiện có rồi liên kết Google"
            );
        }

        User user = new User();
        user.setFullName(pending.fullName());
        user.setEmail(pending.email());
        user.setPhone(request.getPhone());
        user.setPasswordHash(null);
        user.setBirthDate(request.getBirthDate());
        user.setGender(request.getGender());
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        try {
            userRepository.saveAndFlush(user);

            UserIdentity identity = new UserIdentity();
            identity.setUser(user);
            identity.setProvider(GOOGLE_PROVIDER);
            identity.setProviderSubject(pending.subject());
            identityRepository.saveAndFlush(identity);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "Email, số điện thoại hoặc tài khoản Google đã được liên kết với tài khoản khác"
            );
        }

        onboardingStore.delete(request.getOnboardingToken());
        return new LoginResponse(
                jwtUtil.generateToken(user.getId(), user.getRole().name()),
                UserResponse.from(user)
        );
    }

    @Transactional
    public void linkToExistingAccount(UUID userId, String idToken) {
        GoogleIdentityProfile googleProfile = tokenVerifier.verify(idToken);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("Không tìm thấy tài khoản"));
        validateCanLogin(user);

        UserIdentity existingIdentity = identityRepository
                .findByProviderAndProviderSubject(GOOGLE_PROVIDER, googleProfile.subject())
                .orElse(null);
        if (existingIdentity != null) {
            if (existingIdentity.getUser().getId().equals(userId)) {
                return;
            }
            throw new ConflictException("Tài khoản Google đã được liên kết với tài khoản khác");
        }
        if (identityRepository.existsByUser_IdAndProvider(userId, GOOGLE_PROVIDER)) {
            throw new ConflictException("Tài khoản UrbanMart đã liên kết với một tài khoản Google khác");
        }

        UserIdentity identity = new UserIdentity();
        identity.setUser(user);
        identity.setProvider(GOOGLE_PROVIDER);
        identity.setProviderSubject(googleProfile.subject());
        try {
            identityRepository.saveAndFlush(identity);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("Tài khoản Google vừa được liên kết với một tài khoản khác");
        }
    }

    private GoogleOnboardingStore.PendingGoogleRegistration getPending(String token) {
        GoogleOnboardingStore.PendingGoogleRegistration pending = onboardingStore.get(token);
        if (pending == null) {
            throw new BadRequestException("Yêu cầu hoàn tất hồ sơ đã hết hạn. Vui lòng đăng nhập Google lại");
        }
        return pending;
    }

    private void validateCanLogin(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BadRequestException("Tài khoản đã bị khóa");
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(OffsetDateTime.now())) {
            throw new BadRequestException("Tài khoản đang bị khóa");
        }
    }

}
