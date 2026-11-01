package ru.mirea.railway.exception;

import ru.mirea.railway.validation.FieldError;

import java.util.List;

/**
 * Конфликт с текущим состоянием данных: место уже занято, паспорт или email
 * уже зарегистрированы, недопустимый переход статуса.
 *
 * <p>Наследует {@link ValidationException}, поэтому десктопный клиент
 * подсвечивает поле как обычную ошибку ввода, а REST API отвечает кодом 409.
 */
public class ConflictException extends ValidationException {

    public ConflictException(List<FieldError> errors) {
        super(errors);
    }

    public ConflictException(String field, String message) {
        super(field, message);
    }
}
