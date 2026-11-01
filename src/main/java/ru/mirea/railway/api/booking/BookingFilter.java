package ru.mirea.railway.api.booking;

import ru.mirea.railway.model.BookingStatus;

import java.time.LocalDate;

/**
 * Фильтры списка броней (query-параметры коллекции).
 *
 * @param status      статус
 * @param passengerId пассажир
 * @param trainNumber фрагмент номера поезда
 * @param routeFrom   фрагмент станции отправления
 * @param routeTo     фрагмент станции назначения
 * @param dateFrom    отправление не раньше
 * @param dateTo      отправление не позже
 */
public record BookingFilter(BookingStatus status, Long passengerId, String trainNumber, String routeFrom,
                            String routeTo, LocalDate dateFrom, LocalDate dateTo) {

    public BookingFilter withPassengerId(Long id) {
        return new BookingFilter(status, id, trainNumber, routeFrom, routeTo, dateFrom, dateTo);
    }
}
