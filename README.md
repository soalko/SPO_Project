# Railway Booking System
### Система бронирования железнодорожных билетов

[![CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)

Монолитное приложение на Java 21 для бронирования железнодорожных билетов:

- **REST API** (Spring Boot 3.5) с аутентификацией по **JWT** и ролями ADMIN / CASHIER / PASSENGER;
- **десктопный клиент** (JavaFX) и консольное меню — этап 1 (MVP);
- общий слой бизнес-правил и JDBC-репозиториев: правило написано один раз и работает в обоих клиентах;
- PostgreSQL 15, схема ведётся миграциями **Flyway**;
- документация API генерируется из кода (**OpenAPI 3 / Swagger UI**);
- CI/CD в **GitHub Actions**: Checkstyle + PMD → модульные и интеграционные тесты → Docker-образ в GHCR.

```
Клиенты: JavaFX / консоль        HTTP-клиенты (веб, мобильные, Swagger UI)
              │                                  │  JSON + Bearer JWT
              │                   Контроллеры REST (ru.mirea.railway.api.*)
              │                   Сервисы API: права на объект, аудит, транзакции
              └──────────┬───────────────────────┘
          Доменные сервисы и валидаторы (бизнес-правила 1–6)
          JDBC-репозитории (PreparedStatement)
                         │
                   PostgreSQL 15 (Flyway V1–V4)
```

Документация: [API-контракт](docs/API.md) · [схема БД](docs/DATABASE.md) · [OpenAPI](docs/openapi.json)

---

## Быстрый старт

Требуется JDK 21+, Maven 3.9+, PostgreSQL 15.

```bash
# 1. База данных (копия рабочей БД уже создана как spo_railway_booking).
#    С нуля: psql -U postgres -f database/schema.sql && psql -U postgres -d spo_railway_booking -f database/data.sql
# 2. Секреты
cp application-local.example.yml application-local.yml   # пароль БД, JWT-секрет, учётки admin/cashier
# 3. REST API → http://localhost:8080/swagger-ui.html
mvn spring-boot:run
# 4. Десктопный клиент (настройки подключения: src/main/resources/db.properties)
mvn javafx:run
```

Через Docker: `cp .env.example .env && docker compose up --build`.

### Проверки, как в CI

```bash
mvn checkstyle:check                 # стиль кода
mvn -DskipTests compile pmd:check    # статический анализ
TEST_DB_PASSWORD=<пароль> mvn verify # линтеры + 56 модульных + 31 интеграционный тест + покрытие JaCoCo
```

Интеграционные тесты работают с отдельной базой `spo_railway_booking_test`
(переменные `TEST_DB_URL`, `TEST_DB_USER`, `TEST_DB_PASSWORD`) и очищают её перед каждым тестом.

---

## Предметная область

Система предназначена для автоматизации процесса **бронирования
железнодорожных билетов**. Пассажиры могут оформлять брони на поезда
с указанием маршрута, даты, вагона и места; система контролирует
занятость мест, корректность данных и допустимые переходы статусов
бронирования.

**Основные участники и объекты:**
- **Пассажир** — участник предметной области.
- **Бронирование** — основная сущность системы.

---

## Сущности

### 1. Passenger (Пассажир)

| Поле             | Тип          | Ограничения         | Описание                  |
|------------------|--------------|---------------------|---------------------------|
| `id`             | BIGSERIAL    | PK                  | Идентификатор             |
| `full_name`      | VARCHAR(150) | NOT NULL            | ФИО пассажира             |
| `passport_number`| VARCHAR(20)  | NOT NULL, UNIQUE    | Номер паспорта            |
| `email`          | VARCHAR(100) | NOT NULL, UNIQUE    | Email                     |
| `phone`          | VARCHAR(20)  | NOT NULL            | Телефон                   |
| `birth_date`     | DATE         | NOT NULL, CHECK     | Дата рождения             |

### 2. Booking (Бронирование)

| Поле             | Тип           | Ограничения                  | Описание                     |
|------------------|---------------|------------------------------|------------------------------|
| `id`             | BIGSERIAL     | PK                           | Идентификатор                |
| `passenger_id`   | BIGINT        | FK → passengers.id, NOT NULL | Пассажир                     |
| `train_number`   | VARCHAR(10)   | NOT NULL                     | Номер поезда                 |
| `route_from`     | VARCHAR(100)  | NOT NULL                     | Станция отправления          |
| `route_to`       | VARCHAR(100)  | NOT NULL                     | Станция назначения           |
| `departure_date` | DATE          | NOT NULL                     | Дата отправления             |
| `departure_time` | TIME          | NOT NULL                     | Время отправления            |
| `wagon_number`   | INT           | NOT NULL, CHECK ≥ 1          | Номер вагона                 |
| `seat_number`    | INT           | NOT NULL, CHECK ≥ 1          | Номер места                  |
| `price`          | NUMERIC(10,2) | NOT NULL, CHECK > 0          | Стоимость билета             |
| `status`         | VARCHAR(20)   | NOT NULL, CHECK              | Статус брони                 |
| `created_at`     | TIMESTAMP     | NOT NULL, DEFAULT NOW()      | Дата создания                |

### 3. BookingStatus (enum)

| Значение     | Описание                          |
|--------------|-----------------------------------|
| `CREATED`    | Бронь создана                     |
| `CONFIRMED`  | Бронь подтверждена                |
| `PAID`       | Билет оплачен                     |
| `COMPLETED`  | Поездка завершена                 |
| `CANCELLED`  | Бронь отменена                    |

**Связь:** один пассажир → много бронирований (**1:M**).

---

## Бизнес-правила

Все правила реализованы в слое `service`.

| № | Правило                                                                                          |
|---|--------------------------------------------------------------------------------------------------|
| 1 | Нельзя создать бронирование без существующего пассажира (`passenger_id` обязателен и валиден)    |
| 2 | Нельзя забронировать место, которое уже занято на этом поезде, вагоне и дату                     |
| 3 | Номер вагона и места должны быть ≥ 1                                                             |
| 4 | Дата отправления не может быть в прошлом                                                         |
| 5 | Цена билета должна быть > 0                                                                      |
| 6 | Запрещены недопустимые переходы статусов: из `CANCELLED` нельзя никуда; `PAID` — только из `CONFIRMED` |

При нарушении правил выбрасывается `BusinessException` с понятным сообщением.

---

## Создание БД вручную

```bash
psql -U postgres -f database/schema.sql
psql -U postgres -d spo_railway_booking -f database/data.sql
```

Дальнейшие изменения схемы (V2–V4) применяет Flyway при запуске API — см. [docs/DATABASE.md](docs/DATABASE.md).

### Практическая работа № 3

[Развёртывание HTTPS-стенда, мониторинг и воспроизведение испытаний](deploy/pr3/README.md).
