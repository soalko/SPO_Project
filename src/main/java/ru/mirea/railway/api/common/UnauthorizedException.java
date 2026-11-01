package ru.mirea.railway.api.common;

/** Не удалось подтвердить личность: неверный пароль, просроченный или отозванный токен. */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
