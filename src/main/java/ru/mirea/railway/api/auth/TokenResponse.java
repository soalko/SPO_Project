package ru.mirea.railway.api.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import ru.mirea.railway.api.user.UserResponse;

/**
 * Пара токенов после входа, регистрации или обновления.
 *
 * @param accessToken      JWT для заголовка Authorization
 * @param tokenType        всегда Bearer
 * @param expiresIn        срок жизни access-токена, секунд
 * @param refreshToken     токен обновления (одноразовый)
 * @param refreshExpiresIn срок жизни refresh-токена, секунд
 * @param user             текущий пользователь
 */
@Schema(description = "Токены доступа")
public record TokenResponse(String accessToken, String tokenType, long expiresIn,
                            String refreshToken, long refreshExpiresIn, UserResponse user) {
}
