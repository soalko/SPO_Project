package ru.mirea.railway.api.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Смена собственного пароля.
 *
 * @param currentPassword текущий пароль
 * @param newPassword     новый пароль
 */
@Schema(description = "Смена пароля")
public record ChangePasswordRequest(
        @NotBlank(message = "обязательное поле.") String currentPassword,
        @PasswordPolicy String newPassword
) {
}
