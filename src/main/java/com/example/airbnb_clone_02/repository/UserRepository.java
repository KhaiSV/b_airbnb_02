package com.example.airbnb_clone_02.repository;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access for the USER_airbnb table, used by login / registration.
 */
@Repository
public class UserRepository {

    private static final Logger log = LoggerFactory.getLogger(UserRepository.class);

    public static final String PROVIDER_LOCAL = "LOCAL";
    public static final String PROVIDER_GOOGLE = "GOOGLE";

    /** One row of USER_airbnb. passwordHash may be null (Google accounts). */
    public record UserRecord(
            UUID id,
            String username,
            String firstName,
            String lastName,
            String email,
            String phone,
            String passwordHash,
            String avatar,
            String description,
            int joinedYear,
            String provider,
            String googleSub
    ) {}

    private static final String SELECT_COLUMNS = """
            SELECT user_id, user_name, user_first_name, user_last_name, user_email, user_phone,
                   user_password_hash, user_avatar, user_description, user_create_at,
                   user_auth_provider, user_google_sub
            FROM user_airbnb
            """;

    private static final RowMapper<UserRecord> ROW_MAPPER = UserRepository::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Adds the authentication columns/indexes if the DB does not have them yet (idempotent, same as migration_auth.sql).
     * Each statement runs on its own so one failure does not block the others.
     */
    @PostConstruct
    public void ensureSchema() {
        // Database unreachable: skip this whole step right away, otherwise every statement would wait for the full
        // connection-timeout (15s) and slow application startup down by minutes.
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        } catch (Exception ex) {
            log.warn("Database unreachable, skipping auth schema check: {}", ex.getMessage());
            return;
        }
        List<String> statements = List.of(
                "ALTER TABLE user_airbnb ADD COLUMN IF NOT EXISTS user_email VARCHAR(255)",
                "ALTER TABLE user_airbnb ADD COLUMN IF NOT EXISTS user_phone VARCHAR(20)",
                "ALTER TABLE user_airbnb ADD COLUMN IF NOT EXISTS user_auth_provider VARCHAR(20) NOT NULL DEFAULT 'LOCAL'",
                "ALTER TABLE user_airbnb ADD COLUMN IF NOT EXISTS user_google_sub VARCHAR(64)",
                "ALTER TABLE user_airbnb ALTER COLUMN user_password_hash DROP NOT NULL",
                "CREATE UNIQUE INDEX IF NOT EXISTS ux_user_airbnb_email ON user_airbnb (LOWER(user_email))",
                "CREATE UNIQUE INDEX IF NOT EXISTS ux_user_airbnb_google_sub ON user_airbnb (user_google_sub)"
        );
        for (String sql : statements) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception ex) {
                log.warn("Auth schema step failed ({}): {}", sql, ex.getMessage());
            }
        }
    }

    /** Finds a user by username or email (case-insensitive). */
    public Optional<UserRecord> findByLogin(String login) {
        return queryOne(SELECT_COLUMNS + " WHERE LOWER(user_name) = LOWER(?) OR LOWER(user_email) = LOWER(?) "
                + "ORDER BY (LOWER(user_name) = LOWER(?)) DESC LIMIT 1", login, login, login);
    }

    public Optional<UserRecord> findById(UUID id) {
        return queryOne(SELECT_COLUMNS + " WHERE user_id = ?", id);
    }

    public Optional<UserRecord> findByEmail(String email) {
        return queryOne(SELECT_COLUMNS + " WHERE LOWER(user_email) = LOWER(?)", email);
    }

    public Optional<UserRecord> findByGoogleSub(String sub) {
        return queryOne(SELECT_COLUMNS + " WHERE user_google_sub = ?", sub);
    }

    public boolean existsByUsername(String username) {
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_airbnb WHERE LOWER(user_name) = LOWER(?)", Integer.class, username);
        return n != null && n > 0;
    }

    public boolean existsByEmail(String email) {
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_airbnb WHERE LOWER(user_email) = LOWER(?)", Integer.class, email);
        return n != null && n > 0;
    }

    public void insert(UserRecord u) {
        jdbcTemplate.update("""
                        INSERT INTO user_airbnb (user_id, user_name, user_first_name, user_last_name, user_email,
                                                 user_phone, user_password_hash, user_avatar, user_description,
                                                 user_auth_provider, user_google_sub)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                u.id(), u.username(), u.firstName(), u.lastName(), u.email(),
                u.phone(), u.passwordHash(), u.avatar(), u.description(),
                u.provider(), u.googleSub());
    }

    public void updateProfile(UUID id, String firstName, String lastName, String email, String phone, String description) {
        jdbcTemplate.update("""
                        UPDATE user_airbnb
                        SET user_first_name = ?, user_last_name = ?, user_email = ?, user_phone = ?, user_description = ?
                        WHERE user_id = ?
                        """,
                firstName, lastName, email, phone, description, id);
    }

    public void updatePasswordHash(UUID id, String passwordHash) {
        jdbcTemplate.update("UPDATE user_airbnb SET user_password_hash = ? WHERE user_id = ?", passwordHash, id);
    }

    /** Links a Google account to an existing account (same verified email). */
    public void linkGoogle(UUID id, String googleSub, String avatar) {
        jdbcTemplate.update("""
                        UPDATE user_airbnb
                        SET user_google_sub = ?,
                            user_avatar = COALESCE(NULLIF(user_avatar, ''), ?)
                        WHERE user_id = ?
                        """,
                googleSub, avatar, id);
    }

    private Optional<UserRecord> queryOne(String sql, Object... args) {
        List<UserRecord> rows = jdbcTemplate.query(sql, ROW_MAPPER, args);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    private static UserRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
        Timestamp created = rs.getTimestamp("user_create_at");
        int year = created != null ? created.toLocalDateTime().getYear() : java.time.Year.now().getValue();
        return new UserRecord(
                rs.getObject("user_id", UUID.class),
                rs.getString("user_name"),
                rs.getString("user_first_name"),
                rs.getString("user_last_name"),
                rs.getString("user_email"),
                rs.getString("user_phone"),
                rs.getString("user_password_hash"),
                rs.getString("user_avatar"),
                rs.getString("user_description"),
                year,
                rs.getString("user_auth_provider"),
                rs.getString("user_google_sub")
        );
    }
}
