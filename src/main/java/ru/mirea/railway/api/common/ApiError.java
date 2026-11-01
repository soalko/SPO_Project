package ru.mirea.railway.api.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Единый формат ошибки для всех эндпоинтов.
 *
 * @param timestamp момент ошибки
 * @param status    HTTP-код
 * @param error     текст HTTP-кода
 * @param code      машиночитаемый код ошибки (VALIDATION_ERROR, CONFLICT, ...)
 * @param message   сообщение для пользователя на русском языке
 * @param path      путь запроса
 * @param errors    ошибки по полям (для 400 и 409)
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@Schema(description = "Единый формат ошибки API")
public record ApiError(
        OffsetDateTime timestamp,
        int status,
        String error,
        @Schema(example = "VALIDATION_ERROR") String code,
        @Schema(example = "Проверьте правильность заполнения полей") String message,
        @Schema(example = "/api/v1/bookings") String path,
        List<ApiFieldError> errors
) {
}
