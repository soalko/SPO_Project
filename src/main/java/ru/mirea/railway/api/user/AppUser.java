package ru.mirea.railway.api.user;

import java.time.LocalDateTime;

/**
 * Учётная запись пользователя API.
 *
 * @param id           идентификатор
 * @param email        логин (в нижнем регистре)
 * @param passwordHash хеш BCrypt
 * @param role         роль
 * @param passengerId  профиль пассажира (для PASSENGER)
 * @param enabled      активна ли запись
 * @param createdAt    дата создания
 */
public record AppUser(Long id, String email, String passwordHash, Role role,
                      Long passengerId, boolean enabled, LocalDateTime createdAt) {
}
