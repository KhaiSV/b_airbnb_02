package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.security.AppUserDetails;
import com.example.airbnb_clone_02.service.UserAccountService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.UUID;

/** Creates / deletes temporary users in PostgreSQL so tests leave no data behind. */
final class TestUsers {

    static final String PASSWORD = "Test-pass-123";

    private TestUsers() {
    }

    static String uniqueEmail() {
        return "test-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
    }

    static UserRecord register(UserAccountService accounts, String email) {
        return accounts.register("Minh Anh", "Nguyễn", email, PASSWORD, PASSWORD);
    }

    static Authentication authenticationFor(UserRecord user) {
        AppUserDetails details = new AppUserDetails(user.id(), user.username(), user.passwordHash());
        return UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities());
    }

    static void delete(JdbcTemplate jdbc, UUID id) {
        jdbc.update("DELETE FROM user_airbnb WHERE user_id = ?", id);
    }
}
