package ru.mirea.railway.api.user;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Частичное изменение учётной записи (PATCH): передаются только меняемые поля.
 *
 * @param role        новая роль
 * @param enabled     блокировка/разблокировка
 * @param passengerId привязка профиля пассажира
 */
@Schema(description = "Изменение учётной записи (ADMIN)")
public record UpdateUserRequest(Role role, Boolean enabled, Long passengerId) {
}
