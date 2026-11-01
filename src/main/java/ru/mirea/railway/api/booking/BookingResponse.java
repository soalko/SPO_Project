package ru.mirea.railway.api.booking;

import io.swagger.v3.oas.annotations.media.Schema;
import ru.mirea.railway.model.Booking;
import ru.mirea.railway.model.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Бронирование в ответах API.
 *
 * @param id                идентификатор
 * @param passengerId       пассажир
 * @param passengerFullName ФИО пассажира
 * @param trainNumber       поезд
 * @param routeFrom         откуда
 * @param routeTo           куда
 * @param departureDate     дата отправления
 * @param departureTime     время отправления
 * @param wagonNumber       вагон
 * @param seatNumber        место
 * @param price             цена
 * @param status            статус
 * @param statusName        статус по-русски
 * @param createdAt         когда создана
 */
@Schema(description = "Бронирование")
public record BookingResponse(Long id, Long passengerId, String passengerFullName, String trainNumber,
                              String routeFrom, String routeTo, LocalDate departureDate,
                              @Schema(type = "string", example = "08:15:00") LocalTime departureTime,
                              int wagonNumber, int seatNumber, BigDecimal price, BookingStatus status,
                              String statusName, LocalDateTime createdAt) {

    public static BookingResponse from(Booking b, String passengerFullName) {
        return new BookingResponse(b.getId(), b.getPassengerId(), passengerFullName, b.getTrainNumber(),
                b.getRouteFrom(), b.getRouteTo(), b.getDepartureDate(), b.getDepartureTime(), b.getWagonNumber(),
                b.getSeatNumber(), b.getPrice(), b.getStatus(), b.getStatus().getDisplayName(), b.getCreatedAt());
    }
}
