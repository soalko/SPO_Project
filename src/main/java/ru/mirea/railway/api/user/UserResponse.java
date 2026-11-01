package ru.mirea.railway.api.user;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * Учётная запись в ответах API. Хеш пароля наружу не отдаётся.
 *
 * @param id          идентификатор
 * @param email       логин
 * @param role        роль
 * @param passengerId профиль пассажира
 * @param enabled     активна ли запись
 * @param createdAt   дата создания
 */
@Schema(description = "Учётная запись")
public record UserResponse(Long id, String email, Role role, Long passengerId,
                           boolean enabled, LocalDateTime createdAt) {

    public static UserResponse from(AppUser u) {
        return new UserResponse(u.id(), u.email(), u.role(), u.passengerId(), u.enabled(), u.createdAt());
    }
}
