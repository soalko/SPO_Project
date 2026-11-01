package ru.mirea.railway.api.common;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Ошибка конкретного поля запроса.
 *
 * @param field   имя поля в JSON
 * @param label   название поля для пользователя
 * @param message что не так и как исправить
 */
@Schema(description = "Ошибка поля запроса")
public record ApiFieldError(
        @Schema(example = "seatNumber") String field,
        @Schema(example = "Место") String label,
        @Schema(example = "место 23 в вагоне 5 поезда 016А на 12.11.2026 уже занято.") String message
) {
}
