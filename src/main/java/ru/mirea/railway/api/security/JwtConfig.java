package ru.mirea.railway.api.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import ru.mirea.railway.api.config.SecurityProperties;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Ключ, кодировщик и декодер JWT (HMAC-SHA256).
 * Приложение не стартует без секрета достаточной длины.
 */
@Configuration
public class JwtConfig {

    @Bean
    public SecretKey jwtSecretKey(SecurityProperties props) {
        String secret = props.jwtSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < SecurityProperties.MIN_SECRET_BYTES) {
            throw new IllegalStateException("Не задан секрет JWT: укажите переменную окружения JWT_SECRET "
                    + "длиной не менее " + SecurityProperties.MIN_SECRET_BYTES + " символов");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    public JwtDecoder sessionDecoder(SecretKey key, SecurityProperties props, JdbcTemplate jdbc) {
        JwtDecoder signed = jwtDecoder(key, props);
        return token -> {
            Jwt jwt = signed.decode(token);
            CurrentUser actor = CurrentUser.from(jwt);
            Boolean active = jdbc.queryForObject("""
                    SELECT EXISTS (
                        SELECT 1 FROM refresh_tokens t JOIN users u ON u.id = t.user_id
                        WHERE t.access_id = CAST(? AS uuid) AND t.revoked_at IS NULL AND t.expires_at > NOW()
                          AND u.enabled AND u.id = ? AND u.role = ? AND u.passenger_id IS NOT DISTINCT FROM CAST(? AS bigint)
                    )
                    """, Boolean.class, jwt.getId(), actor.id(), actor.role().name(), actor.passengerId());
            if (!Boolean.TRUE.equals(active)) {
                throw new BadJwtException("Сеанс завершён");
            }
            return jwt;
        };
    }

    public JwtDecoder jwtDecoder(SecretKey key, SecurityProperties props) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(props.issuer()));
        decoder.setJwtValidator(validator);
        return decoder;
    }
}
