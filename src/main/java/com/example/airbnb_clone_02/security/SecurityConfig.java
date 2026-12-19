package com.example.airbnb_clone_02.security;

import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.service.UserAccountService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Session key holding the login error message; AuthController reads and removes it. */
    public static final String SESSION_AUTH_ERROR = "AUTH_ERROR";

    private static final String OAUTH_INVALID_USER = "invalid_user";

    @Bean
    public static PasswordEncoder passwordEncoder() {
        return new LegacyAwarePasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            UserAccountService accounts,
            ObjectProvider<ClientRegistrationRepository> clientRegistrations) throws Exception {

        // Remember the page being viewed when redirected to /login (drops Spring's default "?continue" suffix).
        HttpSessionRequestCache requestCache = new HttpSessionRequestCache();
        requestCache.setMatchingRequestParameterName(null);
        AuthSuccessHandler successHandler = new AuthSuccessHandler(requestCache);

        http
                .requestCache(cache -> cache.requestCache(requestCache))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/favicon.ico", "/error").permitAll()
                        // Guests can still browse the home page, search, homestay details and price quotes.
                        .requestMatchers(HttpMethod.GET, "/", "/search", "/homestay/*", "/api/homestay/*/quote").permitAll()
                        .requestMatchers("/login", "/register", "/auth/**", "/oauth2/**", "/login/oauth2/**").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/auth/login")
                        .usernameParameter("username")
                        .passwordParameter("password")
                        .successHandler(successHandler)
                        .failureHandler(failureHandler("Sai tên đăng nhập/email hoặc mật khẩu.")))
                .logout(logout -> logout
                        .logoutUrl("/auth/logout")
                        .logoutSuccessHandler(logoutSuccessHandler())
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(entryPoint()));

        if (clientRegistrations.getIfAvailable() != null) {
            http.oauth2Login(oauth -> oauth
                    .loginPage("/login")
                    .userInfoEndpoint(info -> info.oidcUserService(googleUserService(accounts)))
                    .successHandler(successHandler)
                    .failureHandler(failureHandler("Đăng nhập bằng Google không thành công. Vui lòng thử lại.")));
        }
        return http.build();
    }

    /**
     * Not logged in: calls to /api/** (fetch) get a 401 so the JS can open the login dialog;
     * every other path is redirected to the /login page (remembering the page being viewed).
     */
    private AuthenticationEntryPoint entryPoint() {
        return DelegatingAuthenticationEntryPoint.builder()
                .addEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        PathPatternRequestMatcher.withDefaults().matcher("/api/**"))
                .defaultEntryPoint(new LoginUrlAuthenticationEntryPoint("/login"))
                .build();
    }

    /** After Google has authenticated the user: finds/creates the USER_airbnb row and puts its id on the principal. */
    private OAuth2UserService<OidcUserRequest, OidcUser> googleUserService(UserAccountService accounts) {
        OidcUserService delegate = new OidcUserService();
        return request -> {
            OidcUser oidc = delegate.loadUser(request);
            try {
                UserRecord user = accounts.findOrCreateGoogleUser(
                        oidc.getSubject(),
                        oidc.getEmail(),
                        Boolean.TRUE.equals(oidc.getEmailVerified()),
                        oidc.getGivenName(),
                        oidc.getFamilyName(),
                        oidc.getPicture());
                return new AppOidcUser(List.of(new SimpleGrantedAuthority("ROLE_USER")),
                        oidc.getIdToken(), oidc.getUserInfo(), user.id());
            } catch (IllegalArgumentException ex) {
                throw new OAuth2AuthenticationException(
                        new OAuth2Error(OAUTH_INVALID_USER, ex.getMessage(), null), ex.getMessage(), ex);
            }
        };
    }

    private AuthenticationFailureHandler failureHandler(String defaultMessage) {
        return (request, response, exception) -> {
            String message = defaultMessage;
            if (exception instanceof InternalAuthenticationServiceException
                    && exception.getCause() instanceof DataAccessException) {
                // A broken database is not the user's fault: do not report "wrong password".
                message = "Không thể kết nối cơ sở dữ liệu. Vui lòng thử lại sau.";
            } else if (exception instanceof OAuth2AuthenticationException oauth
                    && OAUTH_INVALID_USER.equals(oauth.getError().getErrorCode())
                    && oauth.getError().getDescription() != null) {
                message = oauth.getError().getDescription();
            }
            request.getSession().setAttribute(SESSION_AUTH_ERROR, message);
            String returnUrl = ReturnUrls.sanitizeOrNull(request.getParameter("returnUrl"));
            String suffix = returnUrl == null ? "" : "?returnUrl=" + java.net.URLEncoder.encode(returnUrl, java.nio.charset.StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + "/login" + suffix);
        };
    }

    private LogoutSuccessHandler logoutSuccessHandler() {
        return (request, response, authentication) -> response.sendRedirect(
                request.getContextPath() + ReturnUrls.sanitize(request.getParameter("returnUrl")));
    }
}
