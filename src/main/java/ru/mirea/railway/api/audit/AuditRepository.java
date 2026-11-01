package ru.mirea.railway.api.audit;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.mirea.railway.api.common.PageQuery;

import java.time.LocalDateTime;
import java.util.List;

/** Доступ к таблице audit_log. */
@Repository
public class AuditRepository {

    private static final RowMapper<AuditEntry> MAPPER = (rs, n) -> new AuditEntry(
            rs.getLong("id"),
            rs.getObject("user_id", Long.class),
            rs.getString("user_email"),
            rs.getString("action"),
            rs.getString("entity_type"),
            rs.getObject("entity_id", Long.class),
            rs.getString("details"),
            rs.getObject("created_at", LocalDateTime.class));

    private final NamedParameterJdbcTemplate jdbc;

    public AuditRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Long userId, String email, String action, String entityType, Long entityId, String details) {
        jdbc.update("""
                INSERT INTO audit_log (user_id, user_email, action, entity_type, entity_id, details)
                VALUES (:uid, :email, :action, :type, :eid, :details)
                """, new MapSqlParameterSource()
                .addValue("uid", userId)
                .addValue("email", email)
                .addValue("action", action)
                .addValue("type", entityType)
                .addValue("eid", entityId)
                .addValue("details", details));
    }

    public List<AuditEntry> findPage(String entityType, Long entityId, Long userId, PageQuery page) {
        MapSqlParameterSource p = params(entityType, entityId, userId)
                .addValue("limit", page.size())
                .addValue("offset", page.offset());
        return jdbc.query("SELECT * FROM audit_log" + where(entityType, entityId, userId)
                + page.orderBy("id") + " LIMIT :limit OFFSET :offset", p, MAPPER);
    }

    public long count(String entityType, Long entityId, Long userId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM audit_log" + where(entityType, entityId, userId),
                params(entityType, entityId, userId), Long.class);
        return n == null ? 0 : n;
    }

    private static String where(String entityType, Long entityId, Long userId) {
        StringBuilder sb = new StringBuilder(" WHERE 1=1");
        if (entityType != null) {
            sb.append(" AND entity_type = :type");
        }
        if (entityId != null) {
            sb.append(" AND entity_id = :eid");
        }
        if (userId != null) {
            sb.append(" AND user_id = :uid");
        }
        return sb.toString();
    }

    private static MapSqlParameterSource params(String entityType, Long entityId, Long userId) {
        return new MapSqlParameterSource()
                .addValue("type", entityType)
                .addValue("eid", entityId)
                .addValue("uid", userId);
    }
}
