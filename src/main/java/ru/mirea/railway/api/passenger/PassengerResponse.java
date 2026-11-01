package ru.mirea.railway.api.passenger;

import io.swagger.v3.oas.annotations.media.Schema;
import ru.mirea.railway.model.Passenger;

import java.time.LocalDate;

/**
 * Пассажир в ответах API.
 *
 * @param id             идентификатор
 * @param fullName       ФИО
 * @param passportNumber паспорт
 * @param email          email
 * @param phone          телефон
 * @param birthDate      дата рождения
 */
@Schema(description = "Пассажир")
public record PassengerResponse(Long id, String fullName, String passportNumber, String email,
                                String phone, LocalDate birthDate) {

    public static PassengerResponse from(Passenger p) {
        return new PassengerResponse(p.getId(), p.getFullName(), p.getPassportNumber(), p.getEmail(),
                p.getPhone(), p.getBirthDate());
    }
}
