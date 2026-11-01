package ru.mirea.railway.support;

import ru.mirea.railway.model.Booking;
import ru.mirea.railway.model.BookingStatus;
import ru.mirea.railway.model.Passenger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/** Корректные тестовые объекты; тесты меняют одно поле и проверяют реакцию правил. */
public final class TestData {

    private TestData() {
    }

    public static Passenger passenger(String passport, String email) {
        return new Passenger("Иванов Иван Иванович", passport, email, "+79001112233", LocalDate.of(1990, 5, 10));
    }

    public static Booking booking(Long passengerId, int wagon, int seat) {
        return new Booking(passengerId, "016А", "Москва", "Санкт-Петербург", LocalDate.now().plusDays(10),
                LocalTime.of(8, 15), wagon, seat, new BigDecimal("3500.00"), BookingStatus.CREATED);
    }
}
