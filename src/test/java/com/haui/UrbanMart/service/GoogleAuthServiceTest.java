package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.GoogleProfileCompletionRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GoogleAuthServiceTest {

    private GoogleIdentityTokenVerifier tokenVerifier;
    private UserRepository userRepository;
    private UserIdentityRepository identityRepository;
    private GoogleOnboardingStore onboardingStore;
    private JwtUtil jwtUtil;
    private GoogleAuthService service;

    @BeforeEach
    void setUp() {
        tokenVerifier = mock(GoogleIdentityTokenVerifier.class);
        userRepository = mock(UserRepository.class);
        identityRepository = mock(UserIdentityRepository.class);
        onboardingStore = mock(GoogleOnboardingStore.class);
        jwtUtil = mock(JwtUtil.class);
        service = new GoogleAuthService(
                tokenVerifier,
                userRepository,
                identityRepository,
                onboardingStore,
                jwtUtil
        );
    }

    @Test
    void newGoogleAccountGetsOnlyAnOnboardingTokenUntilProfileIsCompleted() {
        GoogleIdentityProfile profile = new GoogleIdentityProfile(
                "google-subject",
                "buyer@example.com",
                "Buyer"
        );
        when(tokenVerifier.verify("id-token")).thenReturn(profile);
        when(identityRepository.findByProviderAndProviderSubject("GOOGLE", profile.subject()))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase(profile.email())).thenReturn(Optional.empty());
        when(onboardingStore.create(profile)).thenReturn("opaque-onboarding-token");

        var response = service.login("id-token");

        assertEquals("COMPLETE_PROFILE", response.getAction());
        assertEquals("opaque-onboarding-token", response.getOnboardingToken());
        assertNull(response.getAccessToken());
        verify(jwtUtil, never()).generateToken(any(), any());
    }

    @Test
    void anEmailCollisionRequiresExplicitAccountLinking() {
        GoogleIdentityProfile profile = new GoogleIdentityProfile(
                "google-subject",
                "existing@example.com",
                "Existing"
        );
        when(tokenVerifier.verify("id-token")).thenReturn(profile);
        when(identityRepository.findByProviderAndProviderSubject("GOOGLE", profile.subject()))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase(profile.email())).thenReturn(Optional.of(new User()));

        var response = service.login("id-token");

        assertEquals("LINK_ACCOUNT", response.getAction());
        assertNull(response.getOnboardingToken());
        assertNull(response.getAccessToken());
        verify(onboardingStore, never()).create(any());
    }

    @Test
    void linkedGoogleAccountGetsAnApplicationJwt() {
        GoogleIdentityProfile profile = new GoogleIdentityProfile(
                "google-subject",
                "buyer@example.com",
                "Buyer"
        );
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setFullName("Buyer");
        user.setEmail(profile.email());
        user.setPhone("0901234567");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        UserIdentity identity = new UserIdentity();
        identity.setUser(user);
        when(tokenVerifier.verify("id-token")).thenReturn(profile);
        when(identityRepository.findByProviderAndProviderSubject("GOOGLE", profile.subject()))
                .thenReturn(Optional.of(identity));
        when(jwtUtil.generateToken(user.getId(), UserRole.CUSTOMER.name()))
                .thenReturn("application-jwt");

        var response = service.login("id-token");

        assertEquals("LOGIN", response.getAction());
        assertEquals("application-jwt", response.getAccessToken());
        assertEquals(user.getId(), response.getUser().getId());
    }

    @Test
    void profileCompletionCreatesGoogleCustomerWithoutLocalPassword() {
        String onboardingToken = "opaque-onboarding-token";
        String phone = "0901234567";
        GoogleOnboardingStore.PendingGoogleRegistration pending =
                new GoogleOnboardingStore.PendingGoogleRegistration(
                        "google-subject",
                        "buyer@example.com",
                        "Buyer"
                );
        when(onboardingStore.get(onboardingToken)).thenReturn(pending);
        when(userRepository.existsByPhone(phone)).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase(pending.email())).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        when(identityRepository.saveAndFlush(any(UserIdentity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtUtil.generateToken(any(), eq(UserRole.CUSTOMER.name()))).thenReturn("access-token");

        GoogleProfileCompletionRequest request = new GoogleProfileCompletionRequest();
        request.setOnboardingToken(onboardingToken);
        request.setPhone(phone);
        request.setBirthDate(LocalDate.of(1999, 4, 12));
        request.setGender("Nam");

        var response = service.completeProfile(request);

        assertEquals("access-token", response.getAccessToken());
        assertEquals("buyer@example.com", response.getUser().getEmail());
        assertEquals(UserRole.CUSTOMER, response.getUser().getRole());
        verify(userRepository).saveAndFlush(argThat(user ->
                user.getPasswordHash() == null
                        && user.getPhone().equals(phone)
                        && user.getBirthDate().equals(LocalDate.of(1999, 4, 12))
                        && user.getGender().equals("Nam")
                        && user.getStatus() == UserStatus.ACTIVE
        ));
        verify(identityRepository).saveAndFlush(argThat(identity ->
                identity.getProvider().equals("GOOGLE")
                        && identity.getProviderSubject().equals("google-subject")
        ));
        verify(onboardingStore).delete(onboardingToken);
    }

    @Test
    void profileCompletionRejectsPhoneAlreadyUsedWithoutCreatingAnAccount() {
        String onboardingToken = "opaque-onboarding-token";
        String phone = "0901234567";
        when(onboardingStore.get(onboardingToken)).thenReturn(
                new GoogleOnboardingStore.PendingGoogleRegistration(
                        "google-subject", "buyer@example.com", "Buyer"
                )
        );
        when(userRepository.existsByPhone(phone)).thenReturn(true);

        GoogleProfileCompletionRequest request = new GoogleProfileCompletionRequest();
        request.setOnboardingToken(onboardingToken);
        request.setPhone(phone);

        assertThrows(ConflictException.class, () -> service.completeProfile(request));
        verify(userRepository, never()).saveAndFlush(any());
        verify(identityRepository, never()).saveAndFlush(any());
        verify(onboardingStore, never()).delete(onboardingToken);
    }

    @Test
    void profileCompletionRejectsExpiredOnboardingWithoutCreatingAnAccount() {
        String onboardingToken = "expired-onboarding-token";
        when(onboardingStore.get(onboardingToken)).thenReturn(null);

        GoogleProfileCompletionRequest request = new GoogleProfileCompletionRequest();
        request.setOnboardingToken(onboardingToken);
        request.setPhone("0901234567");

        assertThrows(BadRequestException.class, () -> service.completeProfile(request));
        verify(userRepository, never()).saveAndFlush(any());
        verify(identityRepository, never()).saveAndFlush(any());
    }
}
