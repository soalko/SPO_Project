-- =====================================================================
--  V4. Журнал действий пользователей (кто, что и когда изменил).
--  Дорожная карта, релиз 4: «Журнал действий кассиров (А)».
-- =====================================================================

CREATE TABLE audit_log (
    id           BIGSERIAL    PRIMARY KEY,
    user_id      BIGINT,
    user_email   VARCHAR(100),
    action       VARCHAR(30)  NOT NULL,
    entity_type  VARCHAR(30)  NOT NULL,
    entity_id    BIGINT,
    details      VARCHAR(500),
    created_at   TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_audit_log_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_audit_log_created_at ON audit_log (created_at DESC);
CREATE INDEX idx_audit_log_entity     ON audit_log (entity_type, entity_id);

COMMENT ON TABLE audit_log IS 'Журнал изменений данных через API (аудит)';
