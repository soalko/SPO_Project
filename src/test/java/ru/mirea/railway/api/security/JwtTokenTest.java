package ru.mirea.railway.api.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import ru.mirea.railway.api.auth.TokenService;
import ru.mirea.railway.api.config.SecurityProperties;
import ru.mirea.railway.api.user.AppUser;
import ru.mirea.railway.api.user.Role;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Выпуск и проверка JWT: claims, подпись, издатель, секрет. */
class JwtTokenTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123456";

    private final JwtConfig config = new JwtConfig();
    private TokenService tokens;
    private JwtDecoder decoder;

    private static SecurityProperties props(String secret, String issuer) {
        return new SecurityProperties(secret, issuer, Duration.ofMinutes(15), Duration.ofDays(7),
                5, Duration.ofMinutes(15), List.of());
    }

    @BeforeEach
    void setUp() {
        SecurityProperties p = props(SECRET, "railway-booking-api");
        SecretKey key = config.jwtSecretKey(p);
        tokens = new TokenService(config.jwtEncoder(key), p);
        decoder = config.jwtDecoder(key, p);
    }

    @Test
    void tokenCarriesUserRoleAndPassenger() {
        AppUser user = new AppUser(7L, "p@mail.ru", "hash", Role.PASSENGER, 3L, true, LocalDateTime.now());
        Jwt jwt = decoder.decode(tokens.issueAccessToken(user));
        CurrentUser current = CurrentUser.from(jwt);
        assertThat(current.id()).isEqualTo(7L);
        assertThat(current.role()).isEqualTo(Role.PASSENGER);
        assertThat(current.passengerId()).isEqualTo(3L);
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void tamperedTokenIsRejected() {
        AppUser user = new AppUser(1L, "a@mail.ru", "hash", Role.CASHIER, null, true, LocalDateTime.now());
        String token = tokens.issueAccessToken(user);
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("AAA") ? "BBB" : "AAA");
        assertThatThrownBy(() -> decoder.decode(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenFromOtherIssuerIsRejected() {
        SecurityProperties other = props(SECRET, "someone-else");
        TokenService foreign = new TokenService(config.jwtEncoder(config.jwtSecretKey(other)), other);
        AppUser user = new AppUser(1L, "a@mail.ru", "hash", Role.ADMIN, null, true, LocalDateTime.now());
        assertThatThrownBy(() -> decoder.decode(foreign.issueAccessToken(user))).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRefusedAtStartup() {
        assertThatThrownBy(() -> config.jwtSecretKey(props("short", "x")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refreshTokensAreRandomAndStoredAsHash() {
        String a = tokens.newRefreshToken();
        String b = tokens.newRefreshToken();
        assertThat(a).isNotEqualTo(b);
        assertThat(TokenService.sha256(a)).hasSize(64).isNotEqualTo(a);
    }
}
