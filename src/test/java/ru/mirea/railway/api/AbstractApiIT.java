package ru.mirea.railway.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ru.mirea.railway.api.user.Role;
import ru.mirea.railway.api.user.UserService;

import java.time.LocalDate;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Основа интеграционных тестов API: настоящая PostgreSQL со схемой из миграций Flyway,
 * HTTP-запросы через MockMvc с полной цепочкой безопасности.
 * БД задаётся переменными TEST_DB_URL / TEST_DB_USER / TEST_DB_PASSWORD.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractApiIT {

    protected static final String ADMIN = "admin@test.local";
    protected static final String CASHIER = "cashier@test.local";
    protected static final String STAFF_PASSWORD = "Staff12345";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected UserService users;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> env("TEST_DB_URL",
                "jdbc:postgresql://localhost:5432/spo_railway_booking_test"));
        registry.add("spring.datasource.username", () -> env("TEST_DB_USER", "postgres"));
        registry.add("spring.datasource.password", () -> env("TEST_DB_PASSWORD", "postgres"));
    }

    private static String env(String name, String def) {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? def : v;
    }

    @BeforeEach
    void cleanDatabase() {
        String url = jdbc.queryForObject("SELECT current_database()", String.class);
        if (url == null || !url.contains("test")) {
            throw new IllegalStateException("Интеграционные тесты очищают БД и запускаются только на тестовой базе, "
                    + "а не на " + url);
        }
        jdbc.execute("TRUNCATE audit_log, refresh_tokens, users, bookings, passengers RESTART IDENTITY CASCADE");
        users.createIfAbsent(ADMIN, STAFF_PASSWORD, Role.ADMIN);
        users.createIfAbsent(CASHIER, STAFF_PASSWORD, Role.CASHIER);
    }

    protected String login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return read(r).get("accessToken").asText();
    }

    protected String adminToken() throws Exception {
        return login(ADMIN, STAFF_PASSWORD);
    }

    protected String cashierToken() throws Exception {
        return login(CASHIER, STAFF_PASSWORD);
    }

    protected static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, String token) {
        return req.header(HttpHeaders.AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    protected String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    protected JsonNode read(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsByteArray());
    }

    protected static Map<String, Object> passengerJson(String passport, String email) {
        return Map.of("fullName", "Петров Пётр Петрович", "passportNumber", passport, "email", email,
                "phone", "+79001112233", "birthDate", "1990-05-10");
    }

    protected static Map<String, Object> bookingJson(long passengerId, int wagon, int seat) {
        return Map.of("passengerId", passengerId, "trainNumber", "016А", "routeFrom", "Москва",
                "routeTo", "Санкт-Петербург", "departureDate", LocalDate.now().plusDays(11).toString(),
                "departureTime", "08:15", "wagonNumber", wagon, "seatNumber", seat, "price", 3500);
    }

    protected long createPassenger(String token, String passport, String email) throws Exception {
        MvcResult r = mvc.perform(auth(post("/api/v1/passengers"), token).content(body(passengerJson(passport, email))))
                .andExpect(status().isCreated()).andReturn();
        return read(r).get("id").asLong();
    }

    protected long createBooking(String token, long passengerId, int wagon, int seat) throws Exception {
        MvcResult r = mvc.perform(auth(post("/api/v1/bookings"), token)
                        .content(body(bookingJson(passengerId, wagon, seat))))
                .andExpect(status().isCreated()).andReturn();
        return read(r).get("id").asLong();
    }

    /** Регистрирует пассажира и возвращает его access-токен. */
    protected String registerPassenger(String email, String passport) throws Exception {
        Map<String, Object> req = Map.of("email", email, "password", "Passenger2026",
                "fullName", "Орлов Дмитрий Сергеевич", "passportNumber", passport,
                "phone", "+79161234567", "birthDate", "1998-04-12");
        MvcResult r = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(req))).andExpect(status().isCreated()).andReturn();
        return read(r).get("accessToken").asText();
    }
}
