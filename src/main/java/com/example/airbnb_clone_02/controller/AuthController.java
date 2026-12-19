package com.example.airbnb_clone_02.controller;

import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.security.AppUserDetails;
import com.example.airbnb_clone_02.security.AuthSuccessHandler;
import com.example.airbnb_clone_02.security.ReturnUrls;
import com.example.airbnb_clone_02.security.SecurityConfig;
import com.example.airbnb_clone_02.service.AirbnbDataService;
import com.example.airbnb_clone_02.service.UserAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthController {

    private final UserAccountService accounts;
    private final AirbnbDataService dataService;
    private final boolean googleEnabled;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public AuthController(UserAccountService accounts,
                          AirbnbDataService dataService,
                          ObjectProvider<ClientRegistrationRepository> clientRegistrations) {
        this.accounts = accounts;
        this.dataService = dataService;
        this.googleEnabled = clientRegistrations.getIfAvailable() != null;
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String returnUrl,
                            HttpServletRequest request, Model model) {
        if (dataService.getCurrentUser().isLoggedIn()) {
            return "redirect:/";
        }
        populate(model, "login", returnUrl, takeSessionError(request));
        return "auth";
    }

    @GetMapping("/register")
    public String registerPage(@RequestParam(required = false) String returnUrl, Model model) {
        if (dataService.getCurrentUser().isLoggedIn()) {
            return "redirect:/";
        }
        populate(model, "register", returnUrl, null);
        return "auth";
    }

    @PostMapping("/auth/register")
    public String register(@RequestParam String firstName,
                           @RequestParam String lastName,
                           @RequestParam String email,
                           @RequestParam String password,
                           @RequestParam String confirmPassword,
                           @RequestParam(required = false) String returnUrl,
                           HttpServletRequest request,
                           HttpServletResponse response,
                           Model model) {
        try {
            UserRecord user = accounts.register(firstName, lastName, email, password, confirmPassword);
            signIn(user, request, response);
            return "redirect:" + ReturnUrls.sanitize(returnUrl);
        } catch (IllegalArgumentException ex) {
            populate(model, "register", returnUrl, ex.getMessage());
            model.addAttribute("regFirstName", firstName);
            model.addAttribute("regLastName", lastName);
            model.addAttribute("regEmail", email);
            return "auth";
        } catch (org.springframework.dao.DataAccessException ex) {
            populate(model, "register", returnUrl, "Không thể kết nối cơ sở dữ liệu. Vui lòng thử lại sau.");
            model.addAttribute("regFirstName", firstName);
            model.addAttribute("regLastName", lastName);
            model.addAttribute("regEmail", email);
            return "auth";
        }
    }

    /** Entry point of the "Continue with Google" button: remembers the page to return to, then hands over to Spring Security. */
    @GetMapping("/auth/google")
    public String google(@RequestParam(required = false) String returnUrl, HttpServletRequest request) {
        if (!googleEnabled) {
            request.getSession().setAttribute(SecurityConfig.SESSION_AUTH_ERROR,
                    "Đăng nhập bằng Google chưa được cấu hình.");
            return "redirect:/login";
        }
        String safe = ReturnUrls.sanitizeOrNull(returnUrl);
        if (safe != null) {
            request.getSession().setAttribute(AuthSuccessHandler.SESSION_RETURN_URL, safe);
        }
        return "redirect:/oauth2/authorization/google";
    }

    private void populate(Model model, String mode, String returnUrl, String error) {
        model.addAttribute("authMode", mode);
        model.addAttribute("authError", error);
        model.addAttribute("returnUrl", ReturnUrls.sanitizeOrNull(returnUrl));
    }

    private String takeSessionError(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object error = session.getAttribute(SecurityConfig.SESSION_AUTH_ERROR);
        session.removeAttribute(SecurityConfig.SESSION_AUTH_ERROR);
        return error instanceof String s ? s : null;
    }

    /** Signs the user in right after a successful registration (changes the session id to prevent session fixation). */
    private void signIn(UserRecord user, HttpServletRequest request, HttpServletResponse response) {
        AppUserDetails details = new AppUserDetails(user.id(), user.username(), user.passwordHash());
        UsernamePasswordAuthenticationToken token =
                UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities());
        token.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(token);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
