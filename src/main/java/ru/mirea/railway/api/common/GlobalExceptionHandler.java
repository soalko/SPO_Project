package ru.mirea.railway.api.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ru.mirea.railway.exception.BusinessException;
import ru.mirea.railway.exception.ConflictException;
import ru.mirea.railway.exception.DatabaseException;
import ru.mirea.railway.exception.EntityNotFoundException;
import ru.mirea.railway.exception.ValidationException;
import ru.mirea.railway.validation.FieldError;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Централизованный обработчик ошибок: все эндпоинты отвечают в формате {@link ApiError},
 * а статус-код однозначно говорит клиенту, что произошло.
 * Детали внутренних ошибок (SQL, стек) клиенту не отдаются — только в журнал.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> conflict(ConflictException e, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ErrorCode.CONFLICT,
                "Операция конфликтует с текущими данными", req, toFieldErrors(e.getErrors()));
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiError> validation(ValidationException e, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                "Проверьте правильность заполнения полей", req, toFieldErrors(e.getErrors()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> beanValidation(MethodArgumentNotValidException e, HttpServletRequest req) {
        List<ApiFieldError> errors = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ApiFieldError(fe.getField(), fe.getField(), fe.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                "Проверьте правильность заполнения полей", req, errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> paramValidation(HandlerMethodValidationException e, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                "Некорректные параметры запроса", req, List.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException e, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST,
                "Тело запроса не является корректным JSON или содержит значения неверного типа "
                        + "(даты — ГГГГ-ММ-ДД, время — ЧЧ:ММ, статус — CREATED/CONFIRMED/PAID/COMPLETED/CANCELLED)",
                req, List.of());
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ApiError> badParam(Exception e, HttpServletRequest req) {
        String name = e instanceof MethodArgumentTypeMismatchException m ? m.getName()
                : ((MissingServletRequestParameterException) e).getParameterName();
        return build(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST,
                "Некорректный или отсутствующий параметр «" + name + "»", req, List.of());
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ApiError> notFound(EntityNotFoundException e, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, e.getMessage(), req, List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> noRoute(NoResourceFoundException e, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Ресурс не найден", req, List.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> method(HttpRequestMethodNotSupportedException e, HttpServletRequest req) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, ErrorCode.METHOD_NOT_ALLOWED,
                "Метод " + e.getMethod() + " не поддерживается для этого ресурса", req, List.of());
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiError> unauthorized(UnauthorizedException e, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, e.getMessage(), req, List.of());
    }

    @ExceptionHandler({ForbiddenException.class, AccessDeniedException.class})
    public ResponseEntity<ApiError> forbidden(RuntimeException e, HttpServletRequest req) {
        String msg = e instanceof ForbiddenException ? e.getMessage()
                : "Недостаточно прав для выполнения операции";
        return build(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, msg, req, List.of());
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ApiError> tooMany(TooManyRequestsException e, HttpServletRequest req) {
        ApiError body = body(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_REQUESTS, e.getMessage(), req, List.of());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(body);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> business(BusinessException e, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.BUSINESS_RULE_VIOLATION, e.getMessage(), req, List.of());
    }

    @ExceptionHandler({CannotGetJdbcConnectionException.class, DataAccessResourceFailureException.class})
    public ResponseEntity<ApiError> dbDown(RuntimeException e, HttpServletRequest req) {
        LOG.error("База данных недоступна: {}", e.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE,
                "Сервис временно недоступен, повторите запрос позже", req, List.of());
    }

    @ExceptionHandler(DatabaseException.class)
    public ResponseEntity<ApiError> database(DatabaseException e, HttpServletRequest req) {
        LOG.error("Ошибка БД при {} {}", req.getMethod(), req.getRequestURI(), e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
                "Внутренняя ошибка сервера", req, List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception e, HttpServletRequest req) {
        LOG.error("Необработанная ошибка при {} {}", req.getMethod(), req.getRequestURI(), e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
                "Внутренняя ошибка сервера", req, List.of());
    }

    private static List<ApiFieldError> toFieldErrors(List<FieldError> errors) {
        return errors.stream()
                .map(fe -> new ApiFieldError(FieldNames.toJsonField(fe.field()), fe.field(), fe.message()))
                .toList();
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, ErrorCode code, String message,
                                                  HttpServletRequest req, List<ApiFieldError> errors) {
        return ResponseEntity.status(status).body(body(status, code, message, req, errors));
    }

    /** Формирует тело ошибки; используется и фильтрами безопасности (401/403). */
    public static ApiError body(HttpStatus status, ErrorCode code, String message,
                                HttpServletRequest req, List<ApiFieldError> errors) {
        return new ApiError(OffsetDateTime.now(), status.value(), status.getReasonPhrase(),
                code.name(), message, req.getRequestURI(), errors);
    }
}
