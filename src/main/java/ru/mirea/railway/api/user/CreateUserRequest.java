package ru.mirea.railway.api.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ru.mirea.railway.api.auth.PasswordPolicy;

/**
 * Создание учётной записи администратором.
 *
 * @param email       логин
 * @param password    пароль
 * @param role        роль
 * @param passengerId профиль пассажира (обязателен для роли PASSENGER)
 */
@Schema(description = "Создание учётной записи (ADMIN)")
public record CreateUserRequest(
        @NotBlank(message = "обязательное поле.") @Email(message = "некорректный адрес.")
        @Schema(example = "cashier2@railway.local") String email,
        @PasswordPolicy @Schema(example = "Cashier2pass") String password,
        @NotNull(message = "обязательное поле.") @Schema(example = "CASHIER") Role role,
        Long passengerId
) {
}
