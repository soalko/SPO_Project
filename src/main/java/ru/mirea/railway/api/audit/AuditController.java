package ru.mirea.railway.api.audit;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;

import java.util.Locale;
import java.util.Map;

/** Журнал действий пользователей. Доступно только администратору. */
@RestController
@RequestMapping("/api/v1/audit-log")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Аудит")
public class AuditController {

    private static final Map<String, String> SORT_FIELDS = Map.of("id", "id", "createdAt", "created_at");

    private final AuditRepository repository;

    public AuditController(AuditRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Журнал аудита с фильтрами по объекту и пользователю (новые записи первыми)")
    public ResponseEntity<PageResponse<AuditEntry>> list(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) Long entityId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false, defaultValue = "id,desc") String sort) {
        PageQuery q = PageQuery.of(page, size, sort, SORT_FIELDS, "id");
        String type = entityType == null ? null : entityType.toUpperCase(Locale.ROOT);
        PageResponse<AuditEntry> result = PageResponse.of(
                repository.findPage(type, entityId, userId, q), q, repository.count(type, entityId, userId));
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(result.totalItems())).body(result);
    }
}
