package ru.mirea.railway.api.auth;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import ru.mirea.railway.api.config.SecurityProperties;
import ru.mirea.railway.api.security.TokenClaims;
import ru.mirea.railway.api.user.AppUser;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/** Выпуск access-токенов (JWT) и генерация refresh-токенов. */
@Service
public class TokenService {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final JwtEncoder encoder;
    private final SecurityProperties props;
    private final SecureRandom random = new SecureRandom();

    public TokenService(JwtEncoder encoder, SecurityProperties props) {
        this.encoder = encoder;
        this.props = props;
    }

    /** JWT с ролью и идентификаторами пользователя, подписанный HS256. */
    public String issueAccessToken(AppUser user) {
        return issueAccessToken(user, UUID.randomUUID());
    }

    String issueAccessToken(AppUser user, UUID accessId) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .issuedAt(now)
                .expiresAt(now.plus(props.accessTokenTtl()))
                .subject(String.valueOf(user.id()))
                .id(accessId.toString())
                .claim(TokenClaims.EMAIL, user.email())
                .claim(TokenClaims.ROLES, List.of(user.role().name()));
        if (user.passengerId() != null) {
            claims.claim(TokenClaims.PASSENGER_ID, user.passengerId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    /** Случайный непрозрачный refresh-токен (256 бит). */
    public String newRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 в hex: в БД хранится только хеш refresh-токена. */
    public static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен", e);
        }
    }

    public long accessTtlSeconds() {
        return props.accessTokenTtl().toSeconds();
    }

    public long refreshTtlSeconds() {
        return props.refreshTokenTtl().toSeconds();
    }
}
