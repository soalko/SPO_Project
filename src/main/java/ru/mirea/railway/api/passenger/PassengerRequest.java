package ru.mirea.railway.api.passenger;

import io.swagger.v3.oas.annotations.media.Schema;
import ru.mirea.railway.model.Passenger;

import java.time.LocalDate;

/**
 * Данные пассажира для создания (POST) и полной замены (PUT).
 * Правила полей проверяет доменный PassengerValidator (общий с десктопом).
 *
 * @param fullName       ФИО (3–150 символов, буквы, пробел, дефис)
 * @param passportNumber серия и номер: «4510 123456»
 * @param email          email
 * @param phone          телефон «+7XXXXXXXXXX»
 * @param birthDate      дата рождения (в прошлом, возраст до 150 лет)
 */
@Schema(description = "Пассажир (запрос)")
public record PassengerRequest(
        @Schema(example = "Иванов Иван Иванович") String fullName,
        @Schema(example = "4501 123456") String passportNumber,
        @Schema(example = "ivanov@mail.ru") String email,
        @Schema(example = "+79001112233") String phone,
        @Schema(example = "1985-03-15") LocalDate birthDate
) {

    public Passenger toModel(Long id) {
        return new Passenger(id, trim(fullName), trim(passportNumber), trim(email), trim(phone), birthDate);
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
