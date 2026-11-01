package ru.mirea.railway.api.common;

/** Пользователь аутентифицирован, но не вправе выполнять операцию над этим объектом. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
