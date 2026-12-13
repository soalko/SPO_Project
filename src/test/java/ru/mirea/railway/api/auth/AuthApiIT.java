package ru.mirea.railway.api.auth;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.mirea.railway.api.AbstractApiIT;
import ru.mirea.railway.api.user.Role;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Аутентификация: вход, регистрация, обновление и отзыв токенов, ошибки 401/429. */
class AuthApiIT extends AbstractApiIT {

    @Test
    void requestWithoutTokenIs401InUnifiedFormat() throws Exception {
        mvc.perform(get("/api/v1/bookings"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/v1/bookings"));
    }

    @Test
    void garbageTokenIs401() throws Exception {
        mvc.perform(auth(get("/api/v1/bookings"), "not.a.jwt")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIs401AndDoesNotRevealWhetherUserExists() throws Exception {
        String wrongPassword = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", CASHIER, "password", "wrong-1"))))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownUser = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", "ghost@test.local", "password", "wrong-1"))))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(wrongPassword).get("message"))
                .isEqualTo(json.readTree(unknownUser).get("message"));
    }

    @Test
    void bruteForceIsLimitedWith429() throws Exception {
        String victim = "victim@test.local";
        users.createIfAbsent(victim, STAFF_PASSWORD, Role.CASHIER);
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content(body(Map.of("email", victim, "password", "bad" + i))))
                    .andExpect(status().isUnauthorized());
        }
        // даже верный пароль не принимается, пока действует блокировка
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", victim, "password", STAFF_PASSWORD))))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void loginReturnsTokenPairAndMe() throws Exception {
        String token = cashierToken();
        mvc.perform(auth(get("/api/v1/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CASHIER))
                .andExpect(jsonPath("$.role").value("CASHIER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void registerCreatesPassengerProfileAndAccount() throws Exception {
        String token = registerPassenger("orlov@mail.ru", "4510 654321");
        mvc.perform(auth(get("/api/v1/auth/me"), token))
                .andExpect(jsonPath("$.role").value("PASSENGER"))
                .andExpect(jsonPath("$.passengerId").isNumber());
    }

    @Test
    void registerValidatesPasswordAndPassengerFields() throws Exception {
        Map<String, Object> req = Map.of("email", "x@mail.ru", "password", "short",
                "fullName", "X", "passportNumber", "1", "phone", "1", "birthDate", "1998-04-12");
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("password"));
    }

    @Test
    void duplicateRegistrationIs409() throws Exception {
        registerPassenger("orlov@mail.ru", "4510 654321");
        Map<String, Object> req = Map.of("email", "ORLOV@mail.ru", "password", "Passenger2026",
                "fullName", "Орлов Дмитрий", "passportNumber", "4510 000000",
                "phone", "+79161234567", "birthDate", "1998-04-12");
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
    }

    @Test
    void refreshRotatesTokenAndReuseRevokesAllSessions() throws Exception {
        JsonNode first = read(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", CASHIER, "password", STAFF_PASSWORD)))).andReturn());
        String refresh1 = first.get("refreshToken").asText();

        JsonNode second = read(mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("refreshToken", refresh1)))).andExpect(status().isOk()).andReturn());
        String refresh2 = second.get("refreshToken").asText();
        assertThat(refresh2).isNotEqualTo(refresh1);

        // повтор старого токена = признак кражи: отказ и отзыв всех сеансов
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("refreshToken", refresh1)))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("refreshToken", refresh2)))).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefreshToken() throws Exception {
        JsonNode tokens = read(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", CASHIER, "password", STAFF_PASSWORD)))).andReturn());
        String access = tokens.get("accessToken").asText();
        String refresh = tokens.get("refreshToken").asText();
        mvc.perform(auth(post("/api/v1/auth/logout"), access).content(body(Map.of("refreshToken", refresh))))
                .andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/auth/me"), access)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("refreshToken", refresh)))).andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordRequiresCurrentPassword() throws Exception {
        String token = cashierToken();
        mvc.perform(auth(post("/api/v1/auth/change-password"), token)
                        .content(body(Map.of("currentPassword", "wrong", "newPassword", "NewPass2026"))))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(post("/api/v1/auth/change-password"), token)
                        .content(body(Map.of("currentPassword", STAFF_PASSWORD, "newPassword", "NewPass2026"))))
                .andExpect(status().isNoContent());
        login(CASHIER, "NewPass2026");
    }
}
