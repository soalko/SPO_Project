package ru.mirea.railway.support;

import ru.mirea.railway.model.Passenger;
import ru.mirea.railway.repository.PassengerRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Репозиторий пассажиров в памяти для модульных тестов бизнес-правил. */
public class InMemoryPassengerRepository implements PassengerRepository {

    private final Map<Long, Passenger> data = new LinkedHashMap<>();
    private long seq;

    @Override
    public Passenger save(Passenger p) {
        p.setId(++seq);
        data.put(p.getId(), p);
        return p;
    }

    @Override
    public void update(Passenger p) {
        data.put(p.getId(), p);
    }

    @Override
    public void deleteById(Long id) {
        data.remove(id);
    }

    @Override
    public Optional<Passenger> findById(Long id) {
        return Optional.ofNullable(data.get(id));
    }

    @Override
    public List<Passenger> findAll() {
        return new ArrayList<>(data.values());
    }

    @Override
    public List<Passenger> findByFullNameLike(String fragment) {
        return data.values().stream().filter(p -> p.getFullName().contains(fragment)).toList();
    }

    @Override
    public Optional<Passenger> findByPassportNumber(String passportNumber) {
        return data.values().stream().filter(p -> p.getPassportNumber().equals(passportNumber)).findFirst();
    }

    @Override
    public Optional<Passenger> findByEmail(String email) {
        return data.values().stream().filter(p -> p.getEmail().equals(email)).findFirst();
    }

    @Override
    public boolean existsById(Long id) {
        return data.containsKey(id);
    }

    @Override
    public long count() {
        return data.size();
    }
}
