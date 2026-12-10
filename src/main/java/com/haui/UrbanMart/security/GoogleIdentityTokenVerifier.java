package com.haui.UrbanMart.security;

public interface GoogleIdentityTokenVerifier {
    GoogleIdentityProfile verify(String idToken);
}
