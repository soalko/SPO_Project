package ru.mirea.railway.api.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import ru.mirea.railway.api.common.ErrorCode;
import ru.mirea.railway.api.common.GlobalExceptionHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Ответ 401 в едином формате ошибки, когда токена нет или он недействителен. */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        boolean hasToken = request.getHeader(HttpHeaders.AUTHORIZATION) != null;
        String message = hasToken
                ? "Токен доступа недействителен или истёк. Обновите токен или войдите заново"
                : "Требуется аутентификация: передайте заголовок Authorization: Bearer <токен>";
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), GlobalExceptionHandler.body(
                HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, message, request, List.of()));
    }
}
