package ru.mirea.railway.api.booking;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.SqlLike;
import ru.mirea.railway.model.Booking;
import ru.mirea.railway.model.BookingStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * Постраничная выборка броней с фильтрами для API. Одна выборка с JOIN
 * вместо N+1 запросов за ФИО пассажира. Все значения — параметры запроса.
 */
@Repository
public class BookingQueryRepository {

    /** Поля сортировки: имя в JSON → колонка. */
    public static final Map<String, String> SORT_FIELDS = Map.of(
            "id", "b.id",
            "departureDate", "b.departure_date",
            "price", "b.price",
            "trainNumber", "b.train_number",
            "status", "b.status",
            "createdAt", "b.created_at");

    private static final String SELECT = """
            SELECT b.*, p.full_name AS passenger_full_name
              FROM bookings b
              JOIN passengers p ON p.id = b.passenger_id
            """;

    private static final RowMapper<Row> MAPPER = (rs, n) -> new Row(new Booking(
            rs.getLong("id"),
            rs.getLong("passenger_id"),
            rs.getString("train_number"),
            rs.getString("route_from"),
            rs.getString("route_to"),
            rs.getObject("departure_date", LocalDate.class),
            rs.getObject("departure_time", LocalTime.class),
            rs.getInt("wagon_number"),
            rs.getInt("seat_number"),
            rs.getBigDecimal("price"),
            BookingStatus.fromString(rs.getString("status")),
            rs.getObject("created_at", LocalDateTime.class)),
            rs.getString("passenger_full_name"));

    private final NamedParameterJdbcTemplate jdbc;

    public BookingQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Row> search(BookingFilter f, PageQuery page) {
        MapSqlParameterSource p = params(f)
                .addValue("limit", page.size())
                .addValue("offset", page.offset());
        return jdbc.query(SELECT + where(f) + page.orderBy("b.id") + " LIMIT :limit OFFSET :offset", p, MAPPER);
    }

    public long count(BookingFilter f) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM bookings b" + where(f), params(f), Long.class);
        return n == null ? 0 : n;
    }

    /** Сериализуем конкурирующие операции, прежде чем читать владельца и статус. */
    public void lock(long id) {
        jdbc.queryForList("SELECT id FROM bookings WHERE id = :id FOR UPDATE", Map.of("id", id), Long.class);
    }

    public List<Integer> occupiedSeats(String train, int wagon, LocalDate date) {
        return jdbc.queryForList("""
                SELECT seat_number FROM bookings WHERE train_number = :train AND wagon_number = :wagon
                  AND departure_date = :date AND status <> 'CANCELLED' ORDER BY seat_number
                """, Map.of("train", train, "wagon", wagon, "date", date), Integer.class);
    }

    public String passengerFullName(long passengerId) {
        return jdbc.query("SELECT full_name FROM passengers WHERE id = :id",
                new MapSqlParameterSource("id", passengerId), (rs, n) -> rs.getString(1))
                .stream().findFirst().orElse(null);
    }

    private static String where(BookingFilter f) {
        StringBuilder sb = new StringBuilder(" WHERE 1=1");
        if (f.status() != null) {
            sb.append(" AND b.status = :status");
        }
        if (f.passengerId() != null) {
            sb.append(" AND b.passenger_id = :pid");
        }
        if (notBlank(f.trainNumber())) {
            sb.append(" AND b.train_number ILIKE :train ESCAPE '\\'");
        }
        if (notBlank(f.routeFrom())) {
            sb.append(" AND b.route_from ILIKE :rfrom ESCAPE '\\'");
        }
        if (notBlank(f.routeTo())) {
            sb.append(" AND b.route_to ILIKE :rto ESCAPE '\\'");
        }
        if (f.dateFrom() != null) {
            sb.append(" AND b.departure_date >= :dfrom");
        }
        if (f.dateTo() != null) {
            sb.append(" AND b.departure_date <= :dto");
        }
        return sb.toString();
    }

    private static MapSqlParameterSource params(BookingFilter f) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        if (f.status() != null) {
            p.addValue("status", f.status().name());
        }
        p.addValue("pid", f.passengerId());
        if (notBlank(f.trainNumber())) {
            p.addValue("train", SqlLike.contains(f.trainNumber()));
        }
        if (notBlank(f.routeFrom())) {
            p.addValue("rfrom", SqlLike.contains(f.routeFrom()));
        }
        if (notBlank(f.routeTo())) {
            p.addValue("rto", SqlLike.contains(f.routeTo()));
        }
        p.addValue("dfrom", f.dateFrom());
        p.addValue("dto", f.dateTo());
        return p;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    /**
     * Бронь с ФИО пассажира.
     *
     * @param booking           бронь
     * @param passengerFullName ФИО
     */
    public record Row(Booking booking, String passengerFullName) {
    }
}
