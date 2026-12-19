package com.example.airbnb_clone_02.service;

import com.example.airbnb_clone_02.model.UserProfile;
import com.example.airbnb_clone_02.repository.UserRepository;
import com.example.airbnb_clone_02.repository.UserRepository.UserRecord;
import com.example.airbnb_clone_02.security.AppPrincipal;
import com.example.airbnb_clone_02.security.AppUserDetails;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Registration, login (email/username + password, or Google) and user profiles.
 * Business-rule errors are thrown as IllegalArgumentException with a Vietnamese message to show to the user.
 */
@Service
public class UserAccountService implements UserDetailsService, UserDetailsPasswordService {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final int MIN_PASSWORD = 8;
    private static final int MAX_PASSWORD = 72; // BCrypt limit
    private static final int MAX_NAME = 50;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public UserAccountService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    // --- Spring Security hooks ---

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        if (login == null || login.isBlank()) {
            throw new UsernameNotFoundException("empty login");
        }
        UserRecord u = users.findByLogin(login.trim())
                .orElseThrow(() -> new UsernameNotFoundException("not found"));
        return new AppUserDetails(u.id(), u.username(), u.passwordHash());
    }

    /** Called when an old (SHA-256) hash is upgraded to BCrypt after a successful login. */
    @Override
    public UserDetails updatePassword(UserDetails user, String newPassword) {
        UUID id = ((AppPrincipal) user).getUserId();
        users.updatePasswordHash(id, newPassword);
        return new AppUserDetails(id, user.getUsername(), newPassword);
    }

    // --- Registration ---

    public UserRecord register(String firstName, String lastName, String email,
                               String password, String confirmPassword) {
        String first = clean(firstName);
        String last = clean(lastName);
        String mail = normalizeEmail(email);

        if (first.isEmpty() || last.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập họ và tên.");
        }
        if (first.length() > MAX_NAME || last.length() > MAX_NAME) {
            throw new IllegalArgumentException("Họ và tên tối đa " + MAX_NAME + " ký tự.");
        }
        validateEmail(mail);
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("Mật khẩu phải có ít nhất " + MIN_PASSWORD + " ký tự.");
        }
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_PASSWORD) {
            throw new IllegalArgumentException("Mật khẩu quá dài (tối đa " + MAX_PASSWORD + " byte).");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Mật khẩu nhập lại không khớp.");
        }
        if (users.existsByEmail(mail)) {
            throw new IllegalArgumentException("Email này đã được đăng ký. Hãy đăng nhập hoặc dùng email khác.");
        }

        UserRecord record = new UserRecord(
                UUID.randomUUID(), uniqueUsername(mail), first, last, mail, null,
                passwordEncoder.encode(password), null, null,
                java.time.Year.now().getValue(), UserRepository.PROVIDER_LOCAL, null);
        users.insert(record);
        return record;
    }

    // --- Google ---

    /**
     * Finds or creates the account for a verified Google identity.
     * Matches by "sub" first; otherwise links to the account with the same email; otherwise creates a new one.
     */
    public UserRecord findOrCreateGoogleUser(String sub, String email, boolean emailVerified,
                                             String givenName, String familyName, String picture) {
        if (sub == null || sub.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("Google không trả về đủ thông tin tài khoản.");
        }
        if (!emailVerified) {
            throw new IllegalArgumentException("Email Google của bạn chưa được xác minh.");
        }
        String mail = normalizeEmail(email);

        Optional<UserRecord> bySub = users.findByGoogleSub(sub);
        if (bySub.isPresent()) {
            return bySub.get();
        }
        Optional<UserRecord> byEmail = users.findByEmail(mail);
        if (byEmail.isPresent()) {
            UserRecord existing = byEmail.get();
            users.linkGoogle(existing.id(), sub, picture);
            return users.findById(existing.id()).orElse(existing);
        }

        String first = clean(givenName);
        String last = clean(familyName);
        if (first.isEmpty() && last.isEmpty()) {
            first = mail.substring(0, mail.indexOf('@'));
        }
        UserRecord record = new UserRecord(
                UUID.randomUUID(), uniqueUsername(mail), truncate(first, MAX_NAME), truncate(last, MAX_NAME), mail, null,
                null, picture, null,
                java.time.Year.now().getValue(), UserRepository.PROVIDER_GOOGLE, sub);
        users.insert(record);
        return record;
    }

    // --- Profile ---

    public Optional<UserProfile> findProfile(UUID id) {
        return users.findById(id).map(UserAccountService::toProfile);
    }

    public void updateProfile(UUID id, String firstName, String lastName, String email,
                              String phone, String description) {
        UserRecord current = users.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String first = clean(firstName);
        String last = clean(lastName);
        if (first.isEmpty() || last.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập họ và tên.");
        }
        if (first.length() > MAX_NAME || last.length() > MAX_NAME) {
            throw new IllegalArgumentException("Họ và tên tối đa " + MAX_NAME + " ký tự.");
        }

        // Google accounts keep their email (already verified by Google).
        String mail = current.email();
        if (!UserRepository.PROVIDER_GOOGLE.equals(current.provider())) {
            String requested = normalizeEmail(email);
            validateEmail(requested);
            if (!requested.equalsIgnoreCase(current.email())
                    && users.findByEmail(requested).filter(o -> !o.id().equals(id)).isPresent()) {
                throw new IllegalArgumentException("Email này đã được tài khoản khác sử dụng.");
            }
            mail = requested;
        }

        String phoneClean = phone == null ? null : phone.trim();
        if (phoneClean != null && phoneClean.length() > 20) {
            throw new IllegalArgumentException("Số điện thoại tối đa 20 ký tự.");
        }
        users.updateProfile(id, first, last, mail,
                phoneClean == null || phoneClean.isEmpty() ? null : phoneClean,
                description == null ? null : description.trim());
    }

    // --- helpers ---

    static UserProfile toProfile(UserRecord u) {
        boolean google = UserRepository.PROVIDER_GOOGLE.equals(u.provider());
        UserProfile p = new UserProfile(
                u.id(), u.username(),
                u.firstName() == null ? "" : u.firstName(),
                u.lastName() == null ? "" : u.lastName(),
                u.email() == null ? "" : u.email(),
                u.phone() == null ? "" : u.phone(),
                u.avatar() == null ? "" : u.avatar(),
                u.description() == null ? "" : u.description(),
                u.joinedYear(), google, true);
        p.setGoogleAccount(google);
        return p;
    }

    private void validateEmail(String mail) {
        if (mail.isEmpty() || mail.length() > 255 || !EMAIL.matcher(mail).matches()) {
            throw new IllegalArgumentException("Email không hợp lệ.");
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** Username derived from the part of the email before the @, with a random number appended if it is taken. */
    private String uniqueUsername(String email) {
        String base = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]", "");
        if (base.length() < 3) {
            base = "user";
        }
        base = truncate(base, 40);
        String candidate = base;
        while (users.existsByUsername(candidate)) {
            candidate = base + (1000 + random.nextInt(9000));
        }
        return candidate;
    }
}
