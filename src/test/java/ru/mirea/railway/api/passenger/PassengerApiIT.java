package ru.mirea.railway.api.passenger;

import org.junit.jupiter.api.Test;
import ru.mirea.railway.api.AbstractApiIT;

import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CRUD пассажиров, ошибки валидации и права доступа по ролям и объектам. */
class PassengerApiIT extends AbstractApiIT {

    @Test
    void cashierCrudFlow() throws Exception {
        String token = cashierToken();
        long id = createPassenger(token, "4501 123456", "petrov@mail.ru");

        mvc.perform(auth(get("/api/v1/passengers/" + id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passportNumber").value("4501 123456"));

        Map<String, Object> changed = new HashMap<>(passengerJson("4501 123456", "petrov@mail.ru"));
        changed.put("phone", "+79990001122");
        mvc.perform(auth(put("/api/v1/passengers/" + id), token).content(body(changed)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("+79990001122"));

        mvc.perform(auth(get("/api/v1/passengers?search=петров&size=5"), token))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "1"))
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.totalPages").value(1));

        // удалять пассажиров может только администратор
        mvc.perform(auth(delete("/api/v1/passengers/" + id), token)).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/v1/passengers/" + id), adminToken())).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/passengers/" + id), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void invalidFieldsReturn400WithFieldErrors() throws Exception {
        mvc.perform(auth(post("/api/v1/passengers"), cashierToken())
                        .content(body(Map.of("fullName", "X1", "passportNumber", "123", "email", "bad",
                                "phone", "8900", "birthDate", "2999-01-01"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.length()").value(5))
                .andExpect(jsonPath("$.errors[?(@.field=='passportNumber')].label").value("Паспорт"));
    }

    @Test
    void duplicatePassportIs409() throws Exception {
        String token = cashierToken();
        createPassenger(token, "4501 123456", "one@mail.ru");
        mvc.perform(auth(post("/api/v1/passengers"), token).content(body(passengerJson("4501 123456", "two@mail.ru"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0].field").value("passportNumber"));
    }

    @Test
    void malformedJsonIs400() throws Exception {
        mvc.perform(auth(post("/api/v1/passengers"), cashierToken()).content("{\"birthDate\": \"10.05.1990\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void passengerSeesOnlyOwnProfile() throws Exception {
        long foreign = createPassenger(cashierToken(), "4501 123456", "other@mail.ru");
        String token = registerPassenger("orlov@mail.ru", "4510 654321");
        long own = read(mvc.perform(auth(get("/api/v1/auth/me"), token)).andReturn()).get("passengerId").asLong();

        mvc.perform(auth(get("/api/v1/passengers/" + own), token)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/v1/passengers/" + foreign), token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(auth(get("/api/v1/passengers"), token)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/v1/passengers"), token)
                .content(body(passengerJson("4501 000000", "x@mail.ru")))).andExpect(status().isForbidden());
    }

    @Test
    void unknownSortFieldIs400() throws Exception {
        mvc.perform(auth(get("/api/v1/passengers?sort=password"), cashierToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
    }
}
