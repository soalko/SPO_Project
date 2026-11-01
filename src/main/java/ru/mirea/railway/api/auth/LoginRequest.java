package ru.mirea.railway.api.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Вход по логину и паролю.
 *
 * @param email    логин
 * @param password пароль
 */
@Schema(description = "Вход")
public record LoginRequest(
        @NotBlank(message = "обязательное поле.") @Schema(example = "cashier@railway.local") String email,
        @NotBlank(message = "обязательное поле.") @Schema(example = "Cashier12345") String password
) {
}
