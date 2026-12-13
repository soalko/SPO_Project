package ru.mirea.railway.api;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FinalProjectIT extends AbstractApiIT {

    @Test
    void publicWebClientHasNoAccessToBookingsWithoutLogin() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/rail.js")).andExpect(status().isOk());
        mvc.perform(get("/rail.css")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/bookings")).andExpect(status().isUnauthorized());
    }

    @Test
    void parallelConfirmationOnlyChangesStatusOnce() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        String url = "/api/v1/bookings/" + createBooking(cashier, pid, 5, 23) + "/status";
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Integer> confirm = () -> {
                start.await();
                return mvc.perform(auth(patch(url), cashier).content(body(Map.of("status", "CONFIRMED"))))
                        .andReturn().getResponse().getStatus();
            };
            var first = pool.submit(confirm);
            var second = pool.submit(confirm);
            start.countDown();
            assertThat(java.util.List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 409);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE action='STATUS_CHANGE'", Long.class))
                .isEqualTo(1L);
    }

    @Test
    void seatMapIsScopedToTrainWagonAndDay() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        createBooking(cashier, pid, 5, 23);
        createBooking(cashier, pid, 6, 23);
        for (String key : new String[]{"trainNumber", "departureDate"}) {
            var other = new HashMap<>(bookingJson(pid, 5, 23));
            other.put(key, key.equals("trainNumber") ? "018Б" : LocalDate.now().plusDays(12).toString());
            mvc.perform(auth(post("/api/v1/bookings"), cashier).content(body(other))).andExpect(status().isCreated());
        }
        String url = "/api/v1/bookings/occupied-seats?trainNumber=016А&departureDate=" + LocalDate.now().plusDays(11);
        mvc.perform(get(url + "&wagonNumber=5")).andExpect(status().isUnauthorized());
        mvc.perform(auth(get(url + "&wagonNumber=5"), cashier)).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0]").value(23));
        mvc.perform(auth(get(url + "&wagonNumber=21"), cashier)).andExpect(status().isBadRequest());
    }

    @Test
    void cancellationIsFinalEvenForFullReplacement() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        long id = createBooking(cashier, pid, 5, 23);
        String url = "/api/v1/bookings/" + id;
        mvc.perform(auth(patch(url + "/status"), cashier).content(body(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk());
        mvc.perform(auth(put(url), cashier).content(body(bookingJson(pid, 4, 17)))).andExpect(status().isConflict());
        mvc.perform(auth(get(url), cashier)).andExpect(jsonPath("$.seatNumber").value(23));
    }

    @Test
    void feedbackIsValidatedAndVisibleOnlyToAdministrator() throws Exception {
        String user = registerPassenger("test@mail.ru", "4510 654321");
        String url = "/api/v1/feedback";
        mvc.perform(auth(post(url), user).content(body(Map.of("rating", 6, "message", " "))))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(post(url), user).content(body(Map.of("rating", 4, "message", "  Тест  "))))
                .andExpect(status().isCreated());
        mvc.perform(auth(get(url), user)).andExpect(status().isForbidden());
        mvc.perform(auth(get(url), adminToken())).andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].message").value("Тест"));
    }

    @Test
    void disabledCashierImmediatelyLosesAccess() throws Exception {
        String token = cashierToken();
        long id = read(mvc.perform(auth(get("/api/v1/auth/me"), token)).andReturn()).get("id").asLong();
        mvc.perform(auth(patch("/api/v1/users/" + id), adminToken()).content(body(Map.of("enabled", false))))
                .andExpect(status().isOk());
        mvc.perform(auth(get("/api/v1/passengers"), token)).andExpect(status().isUnauthorized());
    }
}
