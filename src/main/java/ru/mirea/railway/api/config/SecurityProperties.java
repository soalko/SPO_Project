package ru.mirea.railway.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * Настройки безопасности. Секрет подписи JWT задаётся только снаружи
 * (переменная окружения JWT_SECRET или локальный файл, не попадающий в git).
 *
 * @param jwtSecret           секрет HMAC-SHA256, не короче 32 байт
 * @param issuer              издатель токенов (claim iss)
 * @param accessTokenTtl      срок жизни access-токена
 * @param refreshTokenTtl     срок жизни refresh-токена
 * @param maxLoginAttempts    число неудачных входов до временной блокировки
 * @param loginLockDuration   длительность блокировки входа
 * @param corsAllowedOrigins  адреса фронтенда, которым разрешены запросы из браузера
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        String jwtSecret,
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        int maxLoginAttempts,
        Duration loginLockDuration,
        List<String> corsAllowedOrigins
) {
    /** Минимальная длина секрета HS256 по RFC 7518. */
    public static final int MIN_SECRET_BYTES = 32;
}
