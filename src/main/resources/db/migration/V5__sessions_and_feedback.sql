-- Проверка сеанса по jti. Ранее выданные JWT обновляются через /auth/refresh.
ALTER TABLE refresh_tokens ADD COLUMN access_id UUID UNIQUE;
CREATE UNIQUE INDEX uq_passengers_email_ci ON passengers (lower(email));

CREATE TABLE feedback (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    rating SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    message VARCHAR(500) NOT NULL CHECK (length(trim(message)) > 0),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
