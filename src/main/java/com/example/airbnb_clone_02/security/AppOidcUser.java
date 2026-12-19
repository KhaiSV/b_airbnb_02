package com.example.airbnb_clone_02.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.util.Collection;
import java.util.UUID;

public class AppOidcUser extends DefaultOidcUser implements AppPrincipal {

    private final UUID userId;

    public AppOidcUser(Collection<? extends GrantedAuthority> authorities, OidcIdToken idToken,
                       OidcUserInfo userInfo, UUID userId) {
        super(authorities, idToken, userInfo);
        this.userId = userId;
    }

    @Override
    public UUID getUserId() {
        return userId;
    }
}
