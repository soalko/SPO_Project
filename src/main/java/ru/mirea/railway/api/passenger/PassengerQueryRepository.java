package ru.mirea.railway.api.passenger;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.SqlLike;
import ru.mirea.railway.model.Passenger;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Постраничный поиск пассажиров для API (чтение; запись идёт через доменный сервис). */
@Repository
public class PassengerQueryRepository {

    /** Поля сортировки: имя в JSON → колонка. */
    public static final Map<String, String> SORT_FIELDS = Map.of(
            "id", "id", "fullName", "full_name", "birthDate", "birth_date", "email", "email");

    private static final RowMapper<Passenger> MAPPER = (rs, n) -> new Passenger(
            rs.getLong("id"),
            rs.getString("full_name"),
            rs.getString("passport_number"),
            rs.getString("email"),
            rs.getString("phone"),
            rs.getObject("birth_date", LocalDate.class));

    private final NamedParameterJdbcTemplate jdbc;

    public PassengerQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Поиск по фрагменту ФИО, email или паспорта.
     *
     * @param search строка поиска (может быть null)
     * @param page   пагинация
     */
    public List<Passenger> search(String search, PageQuery page) {
        MapSqlParameterSource p = params(search)
                .addValue("limit", page.size())
                .addValue("offset", page.offset());
        return jdbc.query("SELECT * FROM passengers" + where(search) + page.orderBy("id")
                + " LIMIT :limit OFFSET :offset", p, MAPPER);
    }

    public long count(String search) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM passengers" + where(search), params(search), Long.class);
        return n == null ? 0 : n;
    }

    private static String where(String search) {
        if (search == null || search.isBlank()) {
            return "";
        }
        return " WHERE full_name ILIKE :q ESCAPE '\\' OR email ILIKE :q ESCAPE '\\'"
                + " OR passport_number ILIKE :q ESCAPE '\\'";
    }

    private static MapSqlParameterSource params(String search) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        if (search != null && !search.isBlank()) {
            p.addValue("q", SqlLike.contains(search));
        }
        return p;
    }
}
