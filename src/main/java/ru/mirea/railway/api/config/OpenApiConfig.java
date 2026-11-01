package ru.mirea.railway.api.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Configuration;

/**
 * Описание API для OpenAPI 3 / Swagger UI (/swagger-ui.html).
 * Спецификация генерируется из кода, поэтому не расходится с реализацией.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Railway Booking API",
                version = "v1",
                description = "REST API системы бронирования железнодорожных билетов. "
                        + "Аутентификация: JWT (Bearer). Роли: ADMIN, CASHIER, PASSENGER. "
                        + "Ошибки возвращаются в едином формате ApiError."),
        security = @SecurityRequirement(name = OpenApiConfig.BEARER),
        tags = {
                @Tag(name = "Аутентификация", description = "Регистрация, вход, обновление и отзыв токенов"),
                @Tag(name = "Пассажиры", description = "CRUD пассажиров"),
                @Tag(name = "Бронирования", description = "CRUD броней, смена статуса, проверка места"),
                @Tag(name = "Пользователи", description = "Управление учётными записями (ADMIN)"),
                @Tag(name = "Статистика", description = "Сводные показатели продаж"),
                @Tag(name = "Аудит", description = "Журнал действий пользователей (ADMIN)")
        })
@SecurityScheme(
        name = OpenApiConfig.BEARER,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
@SuppressWarnings("checkstyle:HideUtilityClassConstructor") // Spring создаёт экземпляр класса конфигурации
public class OpenApiConfig {

    /** Имя схемы безопасности в спецификации. */
    public static final String BEARER = "bearerAuth";
}
