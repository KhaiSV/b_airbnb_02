package com.example.airbnb_clone_02.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class AppUserDetails implements UserDetails, AppPrincipal {

    private final UUID userId;
    private final String username;
    private final String passwordHash;

    public AppUserDetails(UUID userId, String username, String passwordHash) {
        this.userId = userId;
        this.username = username;
        // Google accounts have no password: use an empty string, the encoder always rejects it.
        this.passwordHash = passwordHash == null ? "" : passwordHash;
    }

    @Override
    public UUID getUserId() {
        return userId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }
}
