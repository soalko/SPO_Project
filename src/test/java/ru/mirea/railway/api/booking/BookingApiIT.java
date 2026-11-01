package ru.mirea.railway.api.booking;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import ru.mirea.railway.api.AbstractApiIT;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CRUD броней, бизнес-правила через API (US-1), жизненный цикл статусов, права пассажира. */
class BookingApiIT extends AbstractApiIT {

    @Test
    void createReadUpdateDelete() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        long id = createBooking(cashier, pid, 5, 23);

        mvc.perform(auth(get("/api/v1/bookings/" + id), cashier))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.statusName").value("Создана"))
                .andExpect(jsonPath("$.passengerFullName").value("Петров Пётр Петрович"));

        Map<String, Object> changed = new HashMap<>(bookingJson(pid, 6, 10));
        changed.put("status", "CONFIRMED");
        mvc.perform(auth(put("/api/v1/bookings/" + id), cashier).content(body(changed)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wagonNumber").value(6))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mvc.perform(auth(delete("/api/v1/bookings/" + id), cashier)).andExpect(status().isForbidden());
        mvc.perform(auth(delete("/api/v1/bookings/" + id), adminToken())).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/bookings/" + id), cashier)).andExpect(status().isNotFound());
    }

    @Test
    void us1OccupiedSeatIs409AndFreeAfterCancellation() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        long first = createBooking(cashier, pid, 5, 23);

        mvc.perform(auth(post("/api/v1/bookings"), cashier).content(body(bookingJson(pid, 5, 23))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.errors[0].field").value("seatNumber"));

        String date = LocalDate.now().plusDays(11).toString();
        String seatUrl = "/api/v1/bookings/seat-availability?trainNumber=016А&wagonNumber=5&seatNumber=23"
                + "&departureDate=" + date;
        mvc.perform(auth(get(seatUrl), cashier)).andExpect(jsonPath("$.available").value(false));

        mvc.perform(auth(patch("/api/v1/bookings/" + first + "/status"), cashier)
                .content(body(Map.of("status", "CANCELLED")))).andExpect(status().isOk());
        mvc.perform(auth(get(seatUrl), cashier)).andExpect(jsonPath("$.available").value(true));
        createBooking(cashier, pid, 5, 23);
    }

    @Test
    void us1ConcurrentSaleOfSameSeatCreatesExactlyOneBooking() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        String payload = body(bookingJson(pid, 7, 7));
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<Integer> call = () -> {
                start.await();
                return mvc.perform(auth(post("/api/v1/bookings"), cashier).content(payload))
                        .andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(call));
        }
        start.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : results) {
            codes.add(f.get());
        }
        pool.shutdown();
        assertThat(codes).containsOnly(201, 409);
        assertThat(codes).filteredOn(c -> c == 201).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bookings", Long.class)).isEqualTo(1L);
    }

    @Test
    void statusLifecycleAndIllegalTransitions() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        long id = createBooking(cashier, pid, 5, 23);
        String url = "/api/v1/bookings/" + id + "/status";

        mvc.perform(auth(patch(url), cashier).content(body(Map.of("status", "PAID"))))
                .andExpect(status().isConflict());
        for (String s : List.of("CONFIRMED", "PAID", "COMPLETED")) {
            mvc.perform(auth(patch(url), cashier).content(body(Map.of("status", s))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(s));
        }
        mvc.perform(auth(patch(url), cashier).content(body(Map.of("status", "CANCELLED"))))
                .andExpect(status().isConflict());
        mvc.perform(auth(patch(url), cashier).content(body(Map.of("status", "UNKNOWN"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void businessRulesAreValidated() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        Map<String, Object> bad = new HashMap<>(bookingJson(pid, 5, 23));
        bad.put("departureDate", LocalDate.now().minusDays(1).toString());
        bad.put("price", 0);
        bad.put("passengerId", 9999);
        MvcResult r = mvc.perform(auth(post("/api/v1/bookings"), cashier).content(body(bad)))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(read(r).get("errors").findValuesAsText("field")).contains("departureDate", "price");

        Map<String, Object> noWagon = new HashMap<>(bookingJson(pid, 5, 23));
        noWagon.remove("wagonNumber");
        mvc.perform(auth(post("/api/v1/bookings"), cashier).content(body(noWagon)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("wagonNumber"));
    }

    @Test
    void filtersPaginationAndSorting() throws Exception {
        String cashier = cashierToken();
        long a = createPassenger(cashier, "4501 123456", "a@mail.ru");
        long b = createPassenger(cashier, "4501 654321", "b@mail.ru");
        for (int seat = 1; seat <= 3; seat++) {
            createBooking(cashier, a, 1, seat);
        }
        createBooking(cashier, b, 2, 1);

        mvc.perform(auth(get("/api/v1/bookings?passengerId=" + a + "&size=2&page=0&sort=id,desc"), cashier))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "3"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].seatNumber").value(3));
        mvc.perform(auth(get("/api/v1/bookings?status=CREATED&trainNumber=016"), cashier))
                .andExpect(jsonPath("$.totalItems").value(4));
        mvc.perform(auth(get("/api/v1/passengers/" + b + "/bookings"), cashier))
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(auth(get("/api/v1/bookings?dateFrom=2030-01-02&dateTo=2030-01-01"), cashier))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passengerBooksForHimselfAndCannotTouchOthers() throws Exception {
        String cashier = cashierToken();
        long other = createPassenger(cashier, "4501 123456", "other@mail.ru");
        long foreignBooking = createBooking(cashier, other, 1, 1);

        String token = registerPassenger("orlov@mail.ru", "4510 654321");
        long own = read(mvc.perform(auth(get("/api/v1/auth/me"), token)).andReturn()).get("passengerId").asLong();

        // passengerId в запросе подменяется на собственный — забронировать на чужое имя нельзя
        MvcResult r = mvc.perform(auth(post("/api/v1/bookings"), token).content(body(bookingJson(other, 3, 3))))
                .andExpect(status().isCreated()).andReturn();
        long ownBooking = read(r).get("id").asLong();
        assertThat(read(r).get("passengerId").asLong()).isEqualTo(own);

        mvc.perform(auth(get("/api/v1/bookings"), token))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(ownBooking));
        mvc.perform(auth(get("/api/v1/bookings/" + foreignBooking), token)).andExpect(status().isForbidden());
        mvc.perform(auth(patch("/api/v1/bookings/" + foreignBooking + "/status"), token)
                .content(body(Map.of("status", "CANCELLED")))).andExpect(status().isForbidden());
        mvc.perform(auth(patch("/api/v1/bookings/" + ownBooking + "/status"), token)
                .content(body(Map.of("status", "CONFIRMED")))).andExpect(status().isForbidden());
        mvc.perform(auth(put("/api/v1/bookings/" + ownBooking), token)
                .content(body(bookingJson(own, 3, 4)))).andExpect(status().isForbidden());
        mvc.perform(auth(patch("/api/v1/bookings/" + ownBooking + "/status"), token)
                .content(body(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}
