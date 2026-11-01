package ru.mirea.railway.api.security;

import org.springframework.security.oauth2.jwt.Jwt;
import ru.mirea.railway.api.user.Role;

import java.util.List;

/**
 * Пользователь, выполняющий запрос (из проверенного JWT).
 *
 * @param id          идентификатор учётной записи
 * @param email       логин
 * @param role        роль
 * @param passengerId профиль пассажира (для роли PASSENGER)
 */
public record CurrentUser(long id, String email, Role role, Long passengerId) {

    public static CurrentUser from(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(TokenClaims.ROLES);
        Role role = Role.valueOf(roles.get(0));
        Object pid = jwt.getClaims().get(TokenClaims.PASSENGER_ID);
        Long passengerId = pid instanceof Number n ? n.longValue() : null;
        return new CurrentUser(Long.parseLong(jwt.getSubject()),
                jwt.getClaimAsString(TokenClaims.EMAIL), role, passengerId);
    }

    /** Сотрудник перевозчика: кассир или администратор. */
    public boolean isStaff() {
        return role == Role.ADMIN || role == Role.CASHIER;
    }

    public boolean isPassenger() {
        return role == Role.PASSENGER;
    }
}
