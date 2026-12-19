package com.example.airbnb_clone_02.security;

import java.util.UUID;

/** Principal for both form login and Google login: always carries the USER_airbnb id. */
public interface AppPrincipal {
    UUID getUserId();
}
