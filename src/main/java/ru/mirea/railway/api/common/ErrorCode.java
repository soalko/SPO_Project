package ru.mirea.railway.api.common;

/** Машиночитаемые коды ошибок API. */
public enum ErrorCode {
    VALIDATION_ERROR,
    MALFORMED_REQUEST,
    BUSINESS_RULE_VIOLATION,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    METHOD_NOT_ALLOWED,
    CONFLICT,
    TOO_MANY_REQUESTS,
    SERVICE_UNAVAILABLE,
    INTERNAL_ERROR
}
