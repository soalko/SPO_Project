package ru.mirea.railway.api.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Запрос с refresh-токеном (обновление или выход).
 *
 * @param refreshToken токен обновления
 */
@Schema(description = "Refresh-токен")
public record RefreshRequest(@NotBlank(message = "обязательное поле.") String refreshToken) {
}
