package ru.mirea.railway.api.booking;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import ru.mirea.railway.model.Booking;
import ru.mirea.railway.model.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Данные брони для создания (POST) и полной замены (PUT).
 * Правила проверяет доменный BookingValidator (общий с десктопом).
 *
 * @param passengerId   пассажир (для роли PASSENGER подставляется свой)
 * @param trainNumber   номер поезда: 3 цифры + заглавная русская буква
 * @param routeFrom     станция отправления
 * @param routeTo       станция назначения
 * @param departureDate дата отправления (не в прошлом, не дальше года)
 * @param departureTime время отправления
 * @param wagonNumber   вагон 1..20
 * @param seatNumber    место 1..50
 * @param price         цена 1000..100000 ₽
 * @param status        статус (только для PUT; при создании всегда CREATED)
 */
@Schema(description = "Бронирование (запрос)")
public record BookingRequest(
        @Schema(example = "1") Long passengerId,
        @Schema(example = "016А") String trainNumber,
        @Schema(example = "Москва") String routeFrom,
        @Schema(example = "Санкт-Петербург") String routeTo,
        @Schema(example = "2026-12-12") LocalDate departureDate,
        @Schema(example = "08:15", type = "string") LocalTime departureTime,
        @NotNull(message = "обязательное поле — укажите номер вагона.") @Schema(example = "5") Integer wagonNumber,
        @NotNull(message = "обязательное поле — укажите номер места.") @Schema(example = "23") Integer seatNumber,
        @Schema(example = "3500.00") BigDecimal price,
        @Schema(example = "CONFIRMED") BookingStatus status
) {

    public Booking toModel(Long id, Long passenger, BookingStatus effectiveStatus) {
        Booking b = new Booking(passenger, trim(trainNumber), trim(routeFrom), trim(routeTo), departureDate,
                departureTime, wagonNumber, seatNumber, price, effectiveStatus);
        b.setId(id);
        return b;
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
