package ru.mirea.railway.api.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.api.security.CurrentUser;
import ru.mirea.railway.api.user.UserResponse;

/** Аутентификация по JWT. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Аутентификация")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/register")
    @SecurityRequirements
    @Operation(summary = "Регистрация пассажира: профиль + учётная запись PASSENGER, сразу выдаются токены")
    public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(service.register(req));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Вход по email и паролю. После 5 неудачных попыток — блокировка на 15 минут (429)")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(service.login(req, http.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Новая пара токенов по refresh-токену (старый refresh-токен отзывается)")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest req) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.refresh(req.refreshToken()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Выход: отзыв refresh-токена")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest req, @AuthenticationPrincipal Jwt jwt) {
        service.logout(req.refreshToken(), CurrentUser.from(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Текущий пользователь")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.me(CurrentUser.from(jwt));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Смена пароля (все refresh-токены пользователя отзываются)")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req,
                                               @AuthenticationPrincipal Jwt jwt) {
        service.changePassword(CurrentUser.from(jwt), req);
        return ResponseEntity.noContent().build();
    }
}
