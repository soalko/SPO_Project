package ru.mirea.railway.api.audit;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * Запись журнала аудита.
 *
 * @param id         идентификатор
 * @param userId     кто выполнил действие
 * @param userEmail  логин на момент действия
 * @param action     действие (CREATE, UPDATE, DELETE, STATUS_CHANGE, ...)
 * @param entityType тип объекта (PASSENGER, BOOKING, USER)
 * @param entityId   id объекта
 * @param details    подробности
 * @param createdAt  когда
 */
@Schema(description = "Запись журнала аудита")
public record AuditEntry(Long id, Long userId, String userEmail, String action, String entityType,
                         Long entityId, String details, LocalDateTime createdAt) {
}
