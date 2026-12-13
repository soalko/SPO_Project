package ru.mirea.railway.api.statistics;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.service.StatisticsService;

import java.util.TreeMap;

/** Для сетевого клиента агрегируем данные в PostgreSQL без загрузки всех броней в JVM. */
@RestController
@RequestMapping("/api/v1/statistics")
@Tag(name = "Статистика")
public class StatisticsController {

    private final JdbcTemplate jdbc;

    public StatisticsController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    @PreAuthorize("hasAnyRole('ADMIN', 'CASHIER')")
    @Operation(summary = "Пассажиры, брони по статусам, средняя цена, число броней по поездам")
    public StatisticsService.Statistics get() {
        var byTrain = new TreeMap<String, Long>();
        jdbc.query("SELECT train_number, count(*) FROM bookings GROUP BY train_number", rs -> {
            byTrain.put(rs.getString(1), rs.getLong(2));
        });
        return jdbc.queryForObject("""
                SELECT (SELECT count(*) FROM passengers), count(*),
                       count(*) FILTER (WHERE status IN ('CREATED', 'CONFIRMED', 'PAID')),
                       count(*) FILTER (WHERE status = 'COMPLETED'),
                       count(*) FILTER (WHERE status = 'CANCELLED'),
                       COALESCE(round(avg(price), 2), 0)
                FROM bookings
                """, (rs, n) -> new StatisticsService.Statistics(rs.getLong(1), rs.getLong(2),
                rs.getLong(3), rs.getLong(4), rs.getLong(5), rs.getBigDecimal(6), byTrain));
    }
}
