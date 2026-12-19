package com.example.airbnb_clone_02.security;

/** Open-redirect protection: only internal paths are allowed as returnUrl. */
public final class ReturnUrls {

    private ReturnUrls() {
    }

    /** @return the valid path, or null if it is empty or unsafe. */
    public static String sanitizeOrNull(String returnUrl) {
        if (returnUrl == null || returnUrl.isBlank()) {
            return null;
        }
        if (!returnUrl.startsWith("/") || returnUrl.startsWith("//") || returnUrl.startsWith("/\\")
                || returnUrl.indexOf('\r') >= 0 || returnUrl.indexOf('\n') >= 0) {
            return null;
        }
        return returnUrl;
    }

    public static String sanitize(String returnUrl) {
        String safe = sanitizeOrNull(returnUrl);
        return safe != null ? safe : "/";
    }
}
