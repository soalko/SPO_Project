package ru.mirea.railway.api.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.railway.api.audit.AuditService;
import ru.mirea.railway.api.common.UnauthorizedException;
import ru.mirea.railway.api.security.CurrentUser;
import ru.mirea.railway.api.security.LoginAttemptService;
import ru.mirea.railway.api.user.AppUser;
import ru.mirea.railway.api.user.Role;
import ru.mirea.railway.api.user.UserRepository;
import ru.mirea.railway.api.user.UserResponse;
import ru.mirea.railway.api.user.UserService;
import ru.mirea.railway.exception.ConflictException;
import ru.mirea.railway.exception.EntityNotFoundException;
import ru.mirea.railway.exception.ValidationException;
import ru.mirea.railway.model.Passenger;
import ru.mirea.railway.service.PassengerService;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Жизненный цикл аутентификации: регистрация, вход, обновление (с ротацией),
 * выход (отзыв), смена пароля.
 */
@Service
public class AuthService {

    private static final String BAD_CREDENTIALS = "Неверный email или пароль";
    private static final String BAD_REFRESH = "Refresh-токен недействителен или истёк. Войдите заново";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PassengerService passengerService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final LoginAttemptService loginAttempts;
    private final AuditService audit;
    private final String dummyHash;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens,
                       PassengerService passengerService, PasswordEncoder passwordEncoder,
                       TokenService tokenService, LoginAttemptService loginAttempts, AuditService audit) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passengerService = passengerService;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.loginAttempts = loginAttempts;
        this.audit = audit;
        // Хеш-заглушка: проверка пароля для несуществующего логина занимает столько же времени,
        // и по времени ответа нельзя узнать, зарегистрирован ли email.
        this.dummyHash = passwordEncoder.encode("timing-attack-protection");
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String email = UserService.normalizeEmail(req.email());
        if (users.existsByEmail(email)) {
            throw new ConflictException("email", "пользователь с адресом " + email + " уже зарегистрирован.");
        }
        Passenger passenger = passengerService.create(new Passenger(
                req.fullName(), req.passportNumber(), email, req.phone(), req.birthDate()));
        long id = users.insert(email, passwordEncoder.encode(req.password()), Role.PASSENGER, passenger.getId());
        AppUser user = users.findById(id).orElseThrow();
        audit.log(new CurrentUser(id, email, Role.PASSENGER, passenger.getId()),
                AuditService.REGISTER, AuditService.USER, id, "пассажир ID=" + passenger.getId());
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest req, String clientIp) {
        String email = UserService.normalizeEmail(req.email());
        String key = clientIp + "|" + email;
        loginAttempts.checkNotBlocked(key);
        AppUser user = users.findByEmail(email).orElse(null);
        String hash = user == null ? dummyHash : user.passwordHash();
        boolean passwordOk = passwordEncoder.matches(req.password(), hash);
        if (user == null || !passwordOk || !user.enabled()) {
            loginAttempts.onFailure(key);
            throw new UnauthorizedException(BAD_CREDENTIALS);
        }
        loginAttempts.onSuccess(key);
        return issueTokens(user);
    }

    /**
     * Обновление пары токенов. Refresh-токен одноразовый: старый отзывается.
     * Повторное предъявление уже отозванного токена означает его кражу —
     * тогда отзываются все сеансы пользователя.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenResponse refresh(String refreshToken) {
        RefreshTokenRepository.StoredToken stored = refreshTokens
                .findByHashForUpdate(TokenService.sha256(refreshToken))
                .orElseThrow(() -> new UnauthorizedException(BAD_REFRESH));
        if (stored.revokedAt() != null) {
            refreshTokens.revokeAllForUser(stored.userId());
            throw new UnauthorizedException(BAD_REFRESH);
        }
        if (stored.expiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException(BAD_REFRESH);
        }
        AppUser user = users.findById(stored.userId())
                .filter(AppUser::enabled)
                .orElseThrow(() -> new UnauthorizedException(BAD_REFRESH));
        refreshTokens.revoke(stored.id());
        return issueTokens(user);
    }

    /** Выход: refresh-токен отзывается. Связанный JWT также теряет силу. */
    @Transactional
    public void logout(String refreshToken, CurrentUser current) {
        refreshTokens.findByHashForUpdate(TokenService.sha256(refreshToken))
                .filter(t -> t.userId() == current.id())
                .ifPresent(t -> refreshTokens.revoke(t.id()));
    }

    @Transactional(readOnly = true)
    public UserResponse me(CurrentUser current) {
        return users.findById(current.id()).map(UserResponse::from)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь", current.id()));
    }

    /** Смена пароля завершает все остальные сеансы пользователя. */
    @Transactional
    public void changePassword(CurrentUser current, ChangePasswordRequest req) {
        AppUser user = users.findById(current.id())
                .orElseThrow(() -> new EntityNotFoundException("Пользователь", current.id()));
        if (!passwordEncoder.matches(req.currentPassword(), user.passwordHash())) {
            throw new ValidationException("currentPassword", "текущий пароль указан неверно.");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw new ValidationException("newPassword", "новый пароль должен отличаться от текущего.");
        }
        users.updatePassword(user.id(), passwordEncoder.encode(req.newPassword()));
        refreshTokens.revokeAllForUser(user.id());
        audit.log(current, AuditService.PASSWORD_CHANGE, AuditService.USER, user.id(), null);
    }

    private TokenResponse issueTokens(AppUser user) {
        String refresh = tokenService.newRefreshToken();
        UUID accessId = UUID.randomUUID();
        refreshTokens.insert(user.id(), accessId, TokenService.sha256(refresh),
                LocalDateTime.now().plusSeconds(tokenService.refreshTtlSeconds()));
        return new TokenResponse(tokenService.issueAccessToken(user, accessId), "Bearer", tokenService.accessTtlSeconds(),
                refresh, tokenService.refreshTtlSeconds(), UserResponse.from(user));
    }
}
