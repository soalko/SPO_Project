package ru.mirea.railway.api.auth;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/** Хранение хешей refresh-токенов. Сами токены в БД не попадают. */
@Repository
public class RefreshTokenRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public RefreshTokenRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(long userId, UUID accessId, String tokenHash, LocalDateTime expiresAt) {
        jdbc.update("""
                        INSERT INTO refresh_tokens (user_id, access_id, token_hash, expires_at)
                        VALUES (:uid, :access, :hash, :exp)
                        """,
                new MapSqlParameterSource()
                        .addValue("uid", userId)
                        .addValue("access", accessId)
                        .addValue("hash", tokenHash)
                        .addValue("exp", expiresAt));
    }

    /** Находит токен и блокирует строку до конца транзакции (защита от двойного обновления). */
    public Optional<StoredToken> findByHashForUpdate(String tokenHash) {
        return jdbc.query("""
                        SELECT id, user_id, expires_at, revoked_at
                          FROM refresh_tokens WHERE token_hash = :hash FOR UPDATE
                        """, new MapSqlParameterSource("hash", tokenHash),
                (rs, n) -> new StoredToken(rs.getLong("id"), rs.getLong("user_id"),
                        rs.getObject("expires_at", LocalDateTime.class),
                        rs.getObject("revoked_at", LocalDateTime.class))).stream().findFirst();
    }

    public void revoke(long id) {
        jdbc.update("UPDATE refresh_tokens SET revoked_at = NOW() WHERE id = :id AND revoked_at IS NULL",
                new MapSqlParameterSource("id", id));
    }

    public void revokeAllForUser(long userId) {
        jdbc.update("UPDATE refresh_tokens SET revoked_at = NOW() WHERE user_id = :uid AND revoked_at IS NULL",
                new MapSqlParameterSource("uid", userId));
    }

    /**
     * Сохранённый refresh-токен.
     *
     * @param id        идентификатор
     * @param userId    владелец
     * @param expiresAt срок действия
     * @param revokedAt когда отозван (null — действует)
     */
    public record StoredToken(long id, long userId, LocalDateTime expiresAt, LocalDateTime revokedAt) {
    }
}
