# Схема базы данных

PostgreSQL 15, база `spo_railway_booking`. Схема ведётся миграциями Flyway
(`src/main/resources/db/migration`), приложение применяет их при старте.

| Версия | Миграция | Что делает |
|---|---|---|
| V1 | `init_schema` | Пассажиры и брони (схема этапа 1, MVP) |
| V2 | `seat_unique_for_active_bookings` | Уникальность места только среди неотменённых броней (US-1) |
| V3 | `users_and_refresh_tokens` | Учётные записи с ролями и refresh-токены для JWT |
| V4 | `audit_log` | Журнал действий пользователей |
| V5 | `sessions_and_feedback` | UUID сеанса, уникальность email без учёта регистра, отзывы |

Перед обновлением БД проверьте наличие совпадающих адресов запросом `SELECT lower(email), count(*) FROM passengers GROUP BY lower(email) HAVING count(*) > 1`. При совпадениях проверьте профили вручную. Миграция не объединяет записи. После обновления старые JWT требуют обновления пары или повторного входа.

```mermaid
erDiagram
    PASSENGERS ||--o{ BOOKINGS : "оформляет"
    PASSENGERS |o--o| USERS : "профиль пассажира"
    USERS ||--o{ REFRESH_TOKENS : "сеансы"
    USERS |o--o{ AUDIT_LOG : "действия"

    USERS |o--o{ FEEDBACK : "отзывы"

    FEEDBACK {
        bigserial id PK
        bigint user_id FK
        smallint rating
        varchar message
        timestamp created_at
    }
    PASSENGERS {
        bigserial id PK
        varchar full_name
        varchar passport_number UK
        varchar email UK
        varchar phone
        date birth_date
    }
    BOOKINGS {
        bigserial id PK
        bigint passenger_id FK
        varchar train_number
        varchar route_from
        varchar route_to
        date departure_date
        time departure_time
        int wagon_number
        int seat_number
        numeric price
        varchar status
        timestamp created_at
    }
    USERS {
        bigserial id PK
        varchar email UK
        varchar password_hash
        varchar role
        bigint passenger_id FK "UK, NULL"
        boolean enabled
        timestamp created_at
    }
    REFRESH_TOKENS {
        bigserial id PK
        bigint user_id FK
        char token_hash UK
        uuid access_id UK
        timestamp expires_at
        timestamp revoked_at
        timestamp created_at
    }
    AUDIT_LOG {
        bigserial id PK
        bigint user_id FK
        varchar user_email
        varchar action
        varchar entity_type
        bigint entity_id
        varchar details
        timestamp created_at
    }
```

## Ограничения и индексы

| Таблица | Ограничение / индекс | Назначение |
|---|---|---|
| bookings | `uq_bookings_active_seat` (частичный UNIQUE, `status <> 'CANCELLED'`) | Одно место продаётся ровно один раз, даже при одновременной продаже |
| bookings | `chk_bookings_*` | Вагон и место ≥ 1, цена > 0, статус из списка, станции различны |
| bookings | `fk_bookings_passenger` ON DELETE CASCADE | Брони удаляются вместе с пассажиром |
| bookings | индексы по passenger_id, status, departure_date, train_number, (route_from, route_to) | Фильтры и сортировки API |
| passengers | `uq_passengers_passport`, `uq_passengers_email`, `uq_passengers_email_ci` | Уникальность бизнес-ключей |
| users | `uq_users_email`, `chk_users_email` (нижний регистр) | Один логин — одна учётная запись |
| users | `chk_users_role` | Роли ADMIN / CASHIER / PASSENGER |
| users | `fk_users_passenger` ON DELETE SET NULL, `uq_users_passenger` | Одна учётная запись на профиль пассажира |
| refresh_tokens | `uq_refresh_tokens_hash`, ON DELETE CASCADE | Хранится только SHA-256 токена |
| audit_log | индексы по created_at, (entity_type, entity_id) | Быстрый просмотр журнала |

## Меры защиты данных

- Пароли — только хеш BCrypt (cost 12) с солью; refresh-токены — только SHA-256.
- Все запросы параметризованы (PreparedStatement / NamedParameterJdbcTemplate); сортировка — по белому списку колонок.
- Секреты (пароль БД, ключ JWT) — вне репозитория: переменные окружения или `application-local.yml` в `.gitignore`.
- Целостность — в схеме: CHECK, UNIQUE, FK; приложение может ошибиться, схема — нет.
