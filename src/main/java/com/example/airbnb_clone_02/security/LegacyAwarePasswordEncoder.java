package com.example.airbnb_clone_02.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/**
 * BCrypt for new passwords. It can still verify the SHA-256 hashes (64 hex characters, unsalted) of the old
 * seed users, and reports {@link #upgradeEncoding} so Spring Security re-encodes them with BCrypt after
 * a successful login.
 */
public class LegacyAwarePasswordEncoder implements PasswordEncoder {

    private static final Pattern SHA256_HEX = Pattern.compile("^[0-9a-fA-F]{64}$");

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence rawPassword) {
        return bcrypt.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null || encodedPassword.isEmpty()) {
            return false;
        }
        if (isLegacy(encodedPassword)) {
            return MessageDigest.isEqual(
                    sha256Hex(rawPassword).getBytes(StandardCharsets.UTF_8),
                    encodedPassword.toLowerCase().getBytes(StandardCharsets.UTF_8));
        }
        return bcrypt.matches(rawPassword, encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return encodedPassword != null && isLegacy(encodedPassword);
    }

    private static boolean isLegacy(String encoded) {
        return SHA256_HEX.matcher(encoded).matches();
    }

    private static String sha256Hex(CharSequence raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
