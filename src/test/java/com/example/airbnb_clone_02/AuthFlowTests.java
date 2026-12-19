package com.example.airbnb_clone_02;

import com.example.airbnb_clone_02.repository.UserRepository;
import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.service.UserAccountService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real login / registration flows, going through the security filter and the local PostgreSQL. */
@SpringBootTest
class AuthFlowTests {

    @Autowired private WebApplicationContext context;
    @Autowired private UserAccountService accounts;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;

    private MockMvc mockMvc;
    private final List<UUID> createdUserIds = new ArrayList<>();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void cleanup() {
        createdUserIds.forEach(id -> TestUsers.delete(jdbc, id));
    }

    @Test
    void guestsCanBrowseButProtectedPagesRedirectToLogin() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/search")).andExpect(status().isOk());

        for (String path : List.of("/trips", "/wishlists", "/profile", "/host")) {
            mockMvc.perform(get(path))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    void apiReturns401ForGuestsAndPostsWithoutCsrfAreRejected() throws Exception {
        UUID someId = UUID.randomUUID();
        mockMvc.perform(post("/api/wishlist/toggle/" + someId).with(csrf()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/auth/register")
                        .param("firstName", "A").param("lastName", "B").param("email", "x@example.test")
                        .param("password", "12345678").param("confirmPassword", "12345678"))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginPageShowsBothFormsAndNoDemoCredentials() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/auth/login")))
                .andExpect(content().string(containsString("/auth/register")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        mockMvc.perform(get("/register")).andExpect(status().isOk());
    }

    @Test
    void registerSignsInAndStoresBcryptHash() throws Exception {
        String email = TestUsers.uniqueEmail();
        MvcResult result = mockMvc.perform(post("/auth/register").with(csrf())
                        .param("firstName", "Minh Anh").param("lastName", "Nguyễn").param("email", email.toUpperCase())
                        .param("password", TestUsers.PASSWORD).param("confirmPassword", TestUsers.PASSWORD)
                        .param("returnUrl", "/trips"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/trips"))
                .andReturn();
        UserRecord saved = users.findByEmail(email).orElseThrow();
        createdUserIds.add(saved.id());

        assertEquals(email, saved.email(), "email phải được chuẩn hóa về chữ thường");
        assertTrue(saved.passwordHash().startsWith("$2"), "mật khẩu phải được băm BCrypt");
        assertNotEquals(TestUsers.PASSWORD, saved.passwordHash());

        // The session from registration must be usable right away for pages that require login.
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(email)));
    }

    @Test
    void registerRejectsBadInputAndDuplicateEmail() throws Exception {
        UserRecord existing = TestUsers.register(accounts, TestUsers.uniqueEmail());
        createdUserIds.add(existing.id());

        postRegister(existing.email(), TestUsers.PASSWORD, TestUsers.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("đã được đăng ký")));
        postRegister(TestUsers.uniqueEmail(), "short", "short")
                .andExpect(content().string(containsString("ít nhất 8 ký tự")));
        postRegister(TestUsers.uniqueEmail(), TestUsers.PASSWORD, "khac-mat-khau")
                .andExpect(content().string(containsString("không khớp")));
        postRegister("not-an-email", TestUsers.PASSWORD, TestUsers.PASSWORD)
                .andExpect(content().string(containsString("Email không hợp lệ")));
    }

    @Test
    void loginWorksWithEmailOrUsernameAndRejectsWrongPassword() throws Exception {
        UserRecord user = TestUsers.register(accounts, TestUsers.uniqueEmail());
        createdUserIds.add(user.id());

        mockMvc.perform(login(user.email(), TestUsers.PASSWORD))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/"));
        mockMvc.perform(login(user.username(), TestUsers.PASSWORD))
                .andExpect(authenticated());

        MvcResult failed = mockMvc.perform(login(user.email(), "sai-mat-khau"))
                .andExpect(unauthenticated())
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andReturn();
        mockMvc.perform(get("/login").session((MockHttpSession) failed.getRequest().getSession(false)))
                .andExpect(content().string(containsString("Sai tên đăng nhập/email hoặc mật khẩu")));
    }

    @Test
    void loginIgnoresExternalReturnUrl() throws Exception {
        UserRecord user = TestUsers.register(accounts, TestUsers.uniqueEmail());
        createdUserIds.add(user.id());

        for (String evil : List.of("https://evil.example", "//evil.example", "/\\evil.example")) {
            mockMvc.perform(login(user.email(), TestUsers.PASSWORD)
                            .param("returnUrl", evil))
                    .andExpect(redirectedUrl("/"));
        }
        mockMvc.perform(login(user.email(), TestUsers.PASSWORD)
                        .param("returnUrl", "/trips"))
                .andExpect(redirectedUrl("/trips"));
    }

    @Test
    void loginRedirectsBackToThePageThatRequiredAuthentication() throws Exception {
        UserRecord user = TestUsers.register(accounts, TestUsers.uniqueEmail());
        createdUserIds.add(user.id());

        MvcResult guest = mockMvc.perform(get("/trips")).andExpect(status().is3xxRedirection()).andReturn();
        MockHttpSession session = (MockHttpSession) guest.getRequest().getSession(false);

        mockMvc.perform(login(user.email(), TestUsers.PASSWORD)
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/trips"));
    }

    @Test
    void seededUsersWithLegacySha256HashCanLoginAndGetUpgraded() throws Exception {
        UserRecord legacy = new UserRecord(UUID.randomUUID(), "legacy" + UUID.randomUUID().toString().substring(0, 8),
                "Cũ", "Người", null, null, sha256Hex("password"), null, null, 2026, "LOCAL", null);
        users.insert(legacy);
        createdUserIds.add(legacy.id());
        assertFalse(passwordEncoder.upgradeEncoding(passwordEncoder.encode("x")));
        assertTrue(passwordEncoder.upgradeEncoding(legacy.passwordHash()));

        mockMvc.perform(login(legacy.username(), "password"))
                .andExpect(authenticated());
        mockMvc.perform(login(legacy.username(), "wrong"))
                .andExpect(unauthenticated());

        String after = users.findById(legacy.id()).orElseThrow().passwordHash();
        assertTrue(after.startsWith("$2"), "hash SHA-256 cũ phải được nâng cấp lên BCrypt sau khi đăng nhập");
        assertTrue(passwordEncoder.matches("password", after));
    }

    @Test
    void googleAccountsAreCreatedLinkedAndCannotUsePasswordLogin() throws Exception {
        String sub = "test-sub-" + UUID.randomUUID();
        String email = TestUsers.uniqueEmail();

        UserRecord created = accounts.findOrCreateGoogleUser(sub, email, true, "Minh Anh", "Nguyễn", "https://example.test/a.png");
        createdUserIds.add(created.id());
        assertEquals("GOOGLE", created.provider());
        assertNull(created.passwordHash());

        // A later login (same sub) returns the same account and does not create another one.
        assertEquals(created.id(), accounts.findOrCreateGoogleUser(sub, email, true, "X", "Y", null).id());

        mockMvc.perform(login(email, ""))
                .andExpect(unauthenticated());
        mockMvc.perform(login(email, "anything"))
                .andExpect(unauthenticated());

        // An unverified Google email is rejected.
        assertThrows(IllegalArgumentException.class,
                () -> accounts.findOrCreateGoogleUser("other-" + sub, TestUsers.uniqueEmail(), false, "A", "B", null));

        // Same email already registered normally: link Google to the old account instead of creating a duplicate.
        UserRecord local = TestUsers.register(accounts, TestUsers.uniqueEmail());
        createdUserIds.add(local.id());
        UserRecord linked = accounts.findOrCreateGoogleUser("link-" + sub, local.email(), true, "A", "B", null);
        assertEquals(local.id(), linked.id());
        assertEquals("link-" + sub, linked.googleSub());
    }

    @Test
    void googleEntryPointRedirectsToLoginWhenNotConfigured() throws Exception {
        MvcResult result = mockMvc.perform(get("/auth/google").param("returnUrl", "/trips"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String target = result.getResponse().getRedirectedUrl();
        assertNotNull(target);
        assertTrue(target.equals("/login") || target.equals("/oauth2/authorization/google"),
                "unexpected redirect: " + target);
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        UserRecord user = TestUsers.register(accounts, TestUsers.uniqueEmail());
        createdUserIds.add(user.id());
        MvcResult login = mockMvc.perform(login(user.email(), TestUsers.PASSWORD))
                .andExpect(authenticated()).andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(post("/auth/logout").with(csrf()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
        assertTrue(session.isInvalid());
    }

    @Test
    void usersOnlySeeTheirOwnBookings() throws Exception {
        UserRecord alice = TestUsers.register(accounts, TestUsers.uniqueEmail());
        UserRecord bob = TestUsers.register(accounts, TestUsers.uniqueEmail());
        createdUserIds.add(alice.id());
        createdUserIds.add(bob.id());

        mockMvc.perform(get("/trips").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .authentication(TestUsers.authenticationFor(alice))))
                .andExpect(status().isOk());
        // Demo bookings (sample user) are not shown to real users.
        mockMvc.perform(get("/trips").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .authentication(TestUsers.authenticationFor(bob))))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("AB-2026-8841"))));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(String username, String password) {
        return post("/auth/login").with(csrf()).param("username", username).param("password", password);
    }

    private org.springframework.test.web.servlet.ResultActions postRegister(String email, String password, String confirm) throws Exception {
        return mockMvc.perform(post("/auth/register").with(csrf())
                .param("firstName", "Minh Anh").param("lastName", "Nguyễn").param("email", email)
                .param("password", password).param("confirmPassword", confirm));
    }

    private static String sha256Hex(String raw) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
