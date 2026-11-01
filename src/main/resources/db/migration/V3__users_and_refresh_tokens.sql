-- =====================================================================
--  V3. Учётные записи и токены обновления для аутентификации (JWT).
--  Роли по дорожной карте: ADMIN (администратор перевозчика),
--  CASHIER (кассир), PASSENGER (пассажир, этап 3 «Билет онлайн»).
-- =====================================================================

CREATE TABLE users (
    id             BIGSERIAL    PRIMARY KEY,
    email          VARCHAR(100) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    passenger_id   BIGINT,
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_users_passenger
        FOREIGN KEY (passenger_id) REFERENCES passengers (id)
        ON DELETE SET NULL,
    CONSTRAINT chk_users_role  CHECK (role IN ('ADMIN', 'CASHIER', 'PASSENGER')),
    CONSTRAINT chk_users_email CHECK (email LIKE '%@%.%' AND email = LOWER(email)),
    CONSTRAINT uq_users_passenger UNIQUE (passenger_id)
);

CREATE UNIQUE INDEX uq_users_email ON users (email);

COMMENT ON TABLE  users               IS 'Учётные записи пользователей API';
COMMENT ON COLUMN users.password_hash IS 'Хеш пароля BCrypt (с солью), пароль в открытом виде не хранится';
COMMENT ON COLUMN users.passenger_id  IS 'Профиль пассажира для роли PASSENGER';

CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT    NOT NULL,
    token_hash  CHAR(64)  NOT NULL,
    expires_at  TIMESTAMP NOT NULL,
    revoked_at  TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

COMMENT ON TABLE  refresh_tokens            IS 'Токены обновления (ротация при каждом обновлении, отзыв при выходе)';
COMMENT ON COLUMN refresh_tokens.token_hash IS 'SHA-256 от токена: сам токен в БД не хранится';
