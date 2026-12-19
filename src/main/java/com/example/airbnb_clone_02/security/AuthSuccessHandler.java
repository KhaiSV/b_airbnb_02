package com.example.airbnb_clone_02.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;

import java.io.IOException;

/**
 * Where to go after a successful login (form or Google): the returnUrl from the form, then the returnUrl stored in
 * the session (Google flow), then the page being viewed before the redirect to /login, then the home page.
 */
public class AuthSuccessHandler implements AuthenticationSuccessHandler {

    public static final String SESSION_RETURN_URL = "AUTH_RETURN_URL";

    private final RequestCache requestCache;

    public AuthSuccessHandler(RequestCache requestCache) {
        this.requestCache = requestCache;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        String target = ReturnUrls.sanitizeOrNull(request.getParameter("returnUrl"));

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object stored = session.getAttribute(SESSION_RETURN_URL);
            session.removeAttribute(SESSION_RETURN_URL);
            if (target == null && stored instanceof String s) {
                target = ReturnUrls.sanitizeOrNull(s);
            }
        }

        SavedRequest saved = requestCache.getRequest(request, response);
        if (target == null && saved != null) {
            target = saved.getRedirectUrl();
        }
        requestCache.removeRequest(request, response);

        response.sendRedirect(target != null ? target : request.getContextPath() + "/");
    }
}
