package ru.mirea.railway.api.booking;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/**
 * Занятость места.
 *
 * @param trainNumber   поезд
 * @param wagonNumber   вагон
 * @param seatNumber    место
 * @param departureDate дата
 * @param available     место свободно
 */
@Schema(description = "Занятость места")
public record SeatAvailabilityResponse(String trainNumber, int wagonNumber, int seatNumber,
                                       LocalDate departureDate, boolean available) {
}
