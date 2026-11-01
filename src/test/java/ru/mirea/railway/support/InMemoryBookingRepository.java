package ru.mirea.railway.support;

import ru.mirea.railway.model.Booking;
import ru.mirea.railway.model.BookingStatus;
import ru.mirea.railway.repository.BookingRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Репозиторий броней в памяти для модульных тестов бизнес-правил. */
public class InMemoryBookingRepository implements BookingRepository {

    private final Map<Long, Booking> data = new LinkedHashMap<>();
    private long seq;

    @Override
    public Booking save(Booking b) {
        b.setId(++seq);
        data.put(b.getId(), copy(b));
        return b;
    }

    @Override
    public void update(Booking b) {
        data.put(b.getId(), copy(b));
    }

    @Override
    public void deleteById(Long id) {
        data.remove(id);
    }

    @Override
    public Optional<Booking> findById(Long id) {
        return Optional.ofNullable(data.get(id)).map(InMemoryBookingRepository::copy);
    }

    @Override
    public List<Booking> findAll() {
        return new ArrayList<>(data.values());
    }

    @Override
    public List<Booking> findByTrainNumber(String trainNumber) {
        return data.values().stream().filter(b -> b.getTrainNumber().contains(trainNumber)).toList();
    }

    @Override
    public List<Booking> findByRoute(String from, String to) {
        return List.of();
    }

    @Override
    public List<Booking> findByPassengerFullName(String fragment) {
        return List.of();
    }

    @Override
    public List<Booking> findByPassengerPassport(String passportNumber) {
        return List.of();
    }

    @Override
    public List<Booking> findByStatus(BookingStatus status) {
        return data.values().stream().filter(b -> b.getStatus() == status).toList();
    }

    @Override
    public List<Booking> findByPassengerId(Long passengerId) {
        return data.values().stream().filter(b -> b.getPassengerId().equals(passengerId)).toList();
    }

    @Override
    public List<Booking> findByDepartureDateBetween(LocalDate from, LocalDate to) {
        return List.of();
    }

    @Override
    public boolean isSeatTaken(String trainNumber, int wagonNumber, int seatNumber, LocalDate departureDate) {
        return data.values().stream().anyMatch(b -> b.getTrainNumber().equals(trainNumber)
                && b.getWagonNumber() == wagonNumber && b.getSeatNumber() == seatNumber
                && b.getDepartureDate().equals(departureDate) && b.getStatus() != BookingStatus.CANCELLED);
    }

    @Override
    public boolean existsById(Long id) {
        return data.containsKey(id);
    }

    @Override
    public long count() {
        return data.size();
    }

    @Override
    public long countByStatus(BookingStatus status) {
        return findByStatus(status).size();
    }

    private static Booking copy(Booking b) {
        Booking c = new Booking(b.getPassengerId(), b.getTrainNumber(), b.getRouteFrom(), b.getRouteTo(),
                b.getDepartureDate(), b.getDepartureTime(), b.getWagonNumber(), b.getSeatNumber(),
                b.getPrice(), b.getStatus());
        c.setId(b.getId());
        return c;
    }
}
