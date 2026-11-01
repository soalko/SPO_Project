package ru.mirea.railway.api.user;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import ru.mirea.railway.api.common.PageQuery;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Доступ к таблице users. Все запросы параметризованы. */
@Repository
public class UserRepository {

    private static final RowMapper<AppUser> MAPPER = (rs, n) -> new AppUser(
            rs.getLong("id"),
            rs.getString("email"),
            rs.getString("password_hash"),
            Role.valueOf(rs.getString("role")),
            rs.getObject("passenger_id", Long.class),
            rs.getBoolean("enabled"),
            rs.getObject("created_at", LocalDateTime.class));

    private final NamedParameterJdbcTemplate jdbc;

    public UserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AppUser> findByEmail(String email) {
        return jdbc.query("SELECT * FROM users WHERE email = :email",
                new MapSqlParameterSource("email", email), MAPPER).stream().findFirst();
    }

    public Optional<AppUser> findById(long id) {
        return jdbc.query("SELECT * FROM users WHERE id = :id",
                new MapSqlParameterSource("id", id), MAPPER).stream().findFirst();
    }

    public boolean existsByEmail(String email) {
        Boolean exists = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM users WHERE email = :email)",
                new MapSqlParameterSource("email", email), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    public long insert(String email, String passwordHash, Role role, Long passengerId) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO users (email, password_hash, role, passenger_id)
                VALUES (:email, :hash, :role, :pid)
                """, new MapSqlParameterSource()
                .addValue("email", email)
                .addValue("hash", passwordHash)
                .addValue("role", role.name())
                .addValue("pid", passengerId), keys, new String[] {"id"});
        Number key = keys.getKey();
        if (key == null) {
            throw new IllegalStateException("БД не вернула id созданного пользователя");
        }
        return key.longValue();
    }

    public void update(long id, Role role, boolean enabled, Long passengerId) {
        jdbc.update("UPDATE users SET role = :role, enabled = :enabled, passenger_id = :pid WHERE id = :id",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("role", role.name())
                        .addValue("enabled", enabled)
                        .addValue("pid", passengerId));
    }

    public void updatePassword(long id, String passwordHash) {
        jdbc.update("UPDATE users SET password_hash = :hash WHERE id = :id",
                new MapSqlParameterSource().addValue("id", id).addValue("hash", passwordHash));
    }

    public void delete(long id) {
        jdbc.update("DELETE FROM users WHERE id = :id", new MapSqlParameterSource("id", id));
    }

    public List<AppUser> findPage(Role role, PageQuery page) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("limit", page.size())
                .addValue("offset", page.offset());
        String where = role == null ? "" : " WHERE role = :role";
        if (role != null) {
            p.addValue("role", role.name());
        }
        return jdbc.query("SELECT * FROM users" + where + page.orderBy("id")
                + " LIMIT :limit OFFSET :offset", p, MAPPER);
    }

    public long count(Role role) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        String where = "";
        if (role != null) {
            where = " WHERE role = :role";
            p.addValue("role", role.name());
        }
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM users" + where, p, Long.class);
        return n == null ? 0 : n;
    }

    public long countEnabledAdmins() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND enabled",
                new MapSqlParameterSource(), Long.class);
        return n == null ? 0 : n;
    }
}
