package ru.mirea.railway.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Контракт API: спецификация OpenAPI генерируется из кода и содержит все эндпоинты.
 * Тест сохраняет актуальную спецификацию в docs/openapi.json.
 */
class OpenApiContractIT extends AbstractApiIT {

    private static final List<String> EXPECTED = List.of(
            "POST /api/v1/auth/register", "POST /api/v1/auth/login", "POST /api/v1/auth/refresh",
            "POST /api/v1/auth/logout", "GET /api/v1/auth/me", "POST /api/v1/auth/change-password",
            "GET /api/v1/passengers", "POST /api/v1/passengers", "GET /api/v1/passengers/{id}",
            "PUT /api/v1/passengers/{id}", "DELETE /api/v1/passengers/{id}", "GET /api/v1/passengers/{id}/bookings",
            "GET /api/v1/bookings", "POST /api/v1/bookings", "GET /api/v1/bookings/{id}",
            "PUT /api/v1/bookings/{id}", "DELETE /api/v1/bookings/{id}", "PATCH /api/v1/bookings/{id}/status",
            "GET /api/v1/bookings/seat-availability", "GET /api/v1/users", "POST /api/v1/users",
            "GET /api/v1/users/{id}", "PATCH /api/v1/users/{id}", "DELETE /api/v1/users/{id}",
            "GET /api/v1/statistics", "GET /api/v1/audit-log",
            "GET /api/v1/bookings/occupied-seats", "GET /api/v1/feedback", "POST /api/v1/feedback");

    @Test
    void specificationListsEveryEndpointAndBearerAuth() throws Exception {
        byte[] spec = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode root = json.readTree(spec);
        List<String> actual = new ArrayList<>();
        root.get("paths").fields().forEachRemaining(p ->
                p.getValue().fieldNames().forEachRemaining(m -> actual.add(m.toUpperCase() + " " + p.getKey())));
        assertThat(actual).containsExactlyInAnyOrderElementsOf(EXPECTED);
        assertThat(root.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");

        Path out = Path.of("docs", "openapi.json");
        Files.createDirectories(out.getParent());
        Files.writeString(out, json.writerWithDefaultPrettyPrinter().writeValueAsString(root),
                StandardCharsets.UTF_8);
    }

    @Test
    void healthIsPublicAndUnknownRouteIs404() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(auth(get("/api/v1/nothing"), cashierToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(auth(post("/api/v1/statistics"), cashierToken()))
                .andExpect(status().isMethodNotAllowed());
    }
}
