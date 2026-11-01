package ru.mirea.railway.api.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * Самостоятельная регистрация пассажира (этап 3 «Билет онлайн»).
 * Создаёт профиль пассажира и учётную запись с ролью PASSENGER.
 *
 * @param email          логин и email пассажира
 * @param password       пароль
 * @param fullName       ФИО
 * @param passportNumber серия и номер паспорта
 * @param phone          телефон
 * @param birthDate      дата рождения
 */
@Schema(description = "Регистрация пассажира")
public record RegisterRequest(
        @NotBlank(message = "обязательное поле.") @Email(message = "некорректный адрес.")
        @Schema(example = "orlov@mail.ru") String email,
        @PasswordPolicy @Schema(example = "Orlov2026pass") String password,
        @Schema(example = "Орлов Дмитрий Сергеевич") String fullName,
        @Schema(example = "4510 654321") String passportNumber,
        @Schema(example = "+79161234567") String phone,
        @Schema(example = "1998-04-12") LocalDate birthDate
) {
}
