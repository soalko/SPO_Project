package ru.mirea.railway.api.booking;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import ru.mirea.railway.model.BookingStatus;

/**
 * Смена статуса брони.
 *
 * @param status новый статус
 */
@Schema(description = "Новый статус брони")
public record StatusChangeRequest(
        @NotNull(message = "обязательное поле.") @Schema(example = "CONFIRMED") BookingStatus status) {
}
