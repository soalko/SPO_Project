package ru.mirea.railway.api.statistics;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.service.StatisticsService;

/** Сводные показатели продаж (общий StatisticsService с десктопом). */
@RestController
@RequestMapping("/api/v1/statistics")
@Tag(name = "Статистика")
public class StatisticsController {

    private final StatisticsService service;

    public StatisticsController(StatisticsService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CASHIER')")
    @Operation(summary = "Пассажиры, брони по статусам, средняя цена, число броней по поездам")
    public StatisticsService.Statistics get() {
        return service.collect();
    }
}
