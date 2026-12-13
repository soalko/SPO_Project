# API-контракт Railway Booking (v1)

Базовый адрес: `http://localhost:8080`. Формат — JSON (UTF-8). Даты — `ГГГГ-ММ-ДД`, время — `ЧЧ:ММ[:СС]`.
Живая спецификация OpenAPI 3: `GET /v3/api-docs`, Swagger UI: `/swagger-ui.html`,
снимок спецификации — [`openapi.json`](openapi.json) (обновляется тестом `OpenApiContractIT`).

## Аутентификация

1. `POST /api/v1/auth/login` (или `/register`) → `accessToken` (JWT, HS256, 15 минут) и `refreshToken` (7 дней).
2. Каждый запрос: заголовок `Authorization: Bearer <accessToken>`.
3. Истёк access-токен → `POST /api/v1/auth/refresh` с `refreshToken`. Refresh-токен одноразовый (ротация);
   повтор уже использованного токена считается кражей и отзывает все сеансы пользователя.
4. `POST /api/v1/auth/logout` отзывает refresh-токен и связанный JWT. С каждой парой связан уникальный jti. При обращении сервер сверяет его с активным сеансом, актуальными ролью, профилем и состоянием аккаунта. После обновления пары используйте новый JWT.

Claims access-токена: `sub` (id пользователя), `email`, `roles` (`["ADMIN"|"CASHIER"|"PASSENGER"]`),
`pid` (id профиля пассажира), `iss`, `iat`, `exp`, `jti`.

## Роли

| Роль | Кто | Права |
|---|---|---|
| `ADMIN` | Администратор перевозчика | Всё: пассажиры, брони (включая удаление), учётные записи, аудит, статистика |
| `CASHIER` | Кассир | Пассажиры и брони (без удаления), статистика |
| `PASSENGER` | Пассажир (онлайн) | Свой профиль, свои брони: создание на себя, просмотр, отмена |

## Таблица маршрутов

| # | Метод | Маршрут | Доступ | Назначение | Успех | Ошибки |
|---|---|---|---|---|---|---|
| 1 | POST | `/api/v1/auth/register` | публичный | Регистрация пассажира: профиль + учётная запись PASSENGER, сразу выдаёт токены | 201 | 400, 409 |
| 2 | POST | `/api/v1/auth/login` | публичный | Вход по email и паролю, выдаёт пару токенов | 200 | 400, 401, 429 |
| 3 | POST | `/api/v1/auth/refresh` | публичный | Новая пара токенов по refresh-токену, старый отзывается | 200 | 400, 401 |
| 4 | POST | `/api/v1/auth/logout` | любая роль | Выход: отзыв refresh-токена | 204 | 401 |
| 5 | GET | `/api/v1/auth/me` | любая роль | Текущий пользователь | 200 | 401 |
| 6 | POST | `/api/v1/auth/change-password` | любая роль | Смена пароля, все сеансы завершаются | 204 | 400, 401 |
| 7 | GET | `/api/v1/passengers` | ADMIN, CASHIER | Список пассажиров: поиск, пагинация, сортировка | 200 | 400, 401, 403 |
| 8 | POST | `/api/v1/passengers` | ADMIN, CASHIER | Зарегистрировать пассажира в кассе | 201 | 400, 403, 409 |
| 9 | GET | `/api/v1/passengers/{id}` | ADMIN, CASHIER, PASSENGER (свой) | Пассажир по id | 200 | 403, 404 |
| 10 | PUT | `/api/v1/passengers/{id}` | ADMIN, CASHIER, PASSENGER (свой) | Полная замена данных пассажира | 200 | 400, 403, 404, 409 |
| 11 | DELETE | `/api/v1/passengers/{id}` | ADMIN | Удалить пассажира вместе с бронями | 204 | 403, 404 |
| 12 | GET | `/api/v1/passengers/{id}/bookings` | все роли (PASSENGER — свои) | Брони пассажира | 200 | 403 |
| 13 | GET | `/api/v1/bookings` | все роли (PASSENGER — только свои) | Список броней: фильтры, пагинация, сортировка | 200 | 400, 401 |
| 14 | POST | `/api/v1/bookings` | все роли (PASSENGER — на себя) | Создать бронь в статусе CREATED | 201 | 400, 403, 409 |
| 15 | GET | `/api/v1/bookings/{id}` | все роли (PASSENGER — своя) | Бронь по id | 200 | 403, 404 |
| 16 | PUT | `/api/v1/bookings/{id}` | ADMIN, CASHIER | Полная замена брони с проверкой места и перехода статуса | 200 | 400, 403, 404, 409 |
| 17 | PATCH | `/api/v1/bookings/{id}/status` | ADMIN, CASHIER; PASSENGER — только отмена своей | Сменить статус по жизненному циклу | 200 | 400, 403, 404, 409 |
| 18 | DELETE | `/api/v1/bookings/{id}` | ADMIN | Удалить бронь | 204 | 403, 404 |
| 19 | GET | `/api/v1/bookings/seat-availability` | все роли | Свободно ли место на поезд/вагон/дату | 200 | 400 |
| 20 | GET | `/api/v1/users` | ADMIN | Учётные записи: фильтр по роли, пагинация | 200 | 403 |
| 21 | POST | `/api/v1/users` | ADMIN | Создать учётную запись (например, кассира) | 201 | 400, 403, 409 |
| 22 | GET | `/api/v1/users/{id}` | ADMIN | Учётная запись по id | 200 | 403, 404 |
| 23 | PATCH | `/api/v1/users/{id}` | ADMIN | Сменить роль, заблокировать, привязать пассажира | 200 | 400, 403, 404, 409 |
| 24 | DELETE | `/api/v1/users/{id}` | ADMIN | Удалить учётную запись (кроме своей) | 204 | 403, 404, 409 |
| 25 | GET | `/api/v1/statistics` | ADMIN, CASHIER | Сводка: пассажиры, брони по статусам, средняя цена, брони по поездам | 200 | 403 |
| 26 | GET | `/api/v1/audit-log` | ADMIN | Журнал действий: фильтры по объекту и пользователю | 200 | 403 |
| 27 | GET | `/api/v1/bookings/occupied-seats` | все роли | Параметры trainNumber, wagonNumber и departureDate. Ответ — массив номеров, например [2, 23] | 200 | 400, 401 |
| 28 | POST | `/api/v1/feedback` | все роли | Оценка rating от 1 до 5 и непустой message до 500 символов | 201 | 400, 401 |
| 29 | GET | `/api/v1/feedback` | ADMIN | Страница отзывов по убыванию id, параметры page и size | 200 | 400, 401, 403 |

Клиент доступен по `/` без токена. Отменённую или завершённую бронь изменить через PUT нельзя. Статус PAID фиксирует приём денег кассиром.

Служебные (без токена): `GET /actuator/health`, `GET /actuator/info`, `GET /v3/api-docs`, `GET /swagger-ui.html`.

## Параметры коллекций

| Коллекция | Фильтры | Сортировка (`sort=поле[,asc|desc]`) |
|---|---|---|
| `/passengers` | `search` — фрагмент ФИО, email или паспорта | `id`, `fullName`, `birthDate`, `email` |
| `/bookings` | `status`, `passengerId`, `trainNumber`, `routeFrom`, `routeTo`, `dateFrom`, `dateTo` | `departureDate` (по умолчанию), `id`, `price`, `trainNumber`, `status`, `createdAt` |
| `/users` | `role` | `id`, `email`, `role`, `createdAt` |
| `/audit-log` | `entityType`, `entityId`, `userId` | `id` (по умолчанию `id,desc`), `createdAt` |

Пагинация: `page` (с 0), `size` (1–100, по умолчанию 20). Ответ:
`{"items": [...], "page": 0, "size": 20, "totalItems": 15, "totalPages": 1}`, плюс заголовок `X-Total-Count`.

## Пример: создать бронь

```http
POST /api/v1/bookings
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
Content-Type: application/json

{"passengerId": 1, "trainNumber": "016А", "routeFrom": "Москва", "routeTo": "Санкт-Петербург",
 "departureDate": "2027-01-12", "departureTime": "08:15", "wagonNumber": 5, "seatNumber": 23, "price": 3500}
```

`201 Created`, `Location: /api/v1/bookings/16`:

```json
{"id": 16, "passengerId": 1, "passengerFullName": "Иванов Иван Иванович", "trainNumber": "016А",
 "routeFrom": "Москва", "routeTo": "Санкт-Петербург", "departureDate": "2027-01-12",
 "departureTime": "08:15:00", "wagonNumber": 5, "seatNumber": 23, "price": 3500.00,
 "status": "CREATED", "statusName": "Создана", "createdAt": "2026-11-01T16:38:46.936511"}
```

## Единый формат ошибки

```json
{"timestamp": "2026-11-01T16:38:46.961+03:00", "status": 409, "error": "Conflict", "code": "CONFLICT",
 "message": "Операция конфликтует с текущими данными", "path": "/api/v1/bookings",
 "errors": [{"field": "seatNumber", "label": "Место",
             "message": "место 23 в вагоне 5 поезда 016А на 12.01.2027 уже занято. Выберите другое место или вагон."}]}
```

| HTTP | `code` | Когда |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Поля не прошли проверку (список в `errors`) |
| 400 | `MALFORMED_REQUEST` | Некорректный JSON, неверный тип или параметр |
| 400 | `BUSINESS_RULE_VIOLATION` | Нарушено бизнес-правило без привязки к полю |
| 401 | `UNAUTHORIZED` | Нет токена, токен истёк или подделан, неверный пароль |
| 403 | `FORBIDDEN` | Роли не хватает прав или объект чужой |
| 404 | `NOT_FOUND` | Объект или маршрут не найден |
| 405 | `METHOD_NOT_ALLOWED` | Метод не поддерживается ресурсом |
| 409 | `CONFLICT` | Место занято, паспорт/email заняты, недопустимый переход статуса |
| 429 | `TOO_MANY_REQUESTS` | Превышен лимит попыток входа (заголовок `Retry-After`) |
| 503 | `SERVICE_UNAVAILABLE` | База данных недоступна |
| 500 | `INTERNAL_ERROR` | Внутренняя ошибка (детали только в журнале сервера) |
