package ru.mirea.railway.api.admin;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import ru.mirea.railway.api.AbstractApiIT;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Учётные записи, журнал аудита и статистика. */
class AdminApiIT extends AbstractApiIT {

    @Test
    void adminManagesUsers() throws Exception {
        String admin = adminToken();
        MvcResult r = mvc.perform(auth(post("/api/v1/users"), admin)
                        .content(body(Map.of("email", "New.Cashier@test.local", "password", "Cashier2026",
                                "role", "CASHIER"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new.cashier@test.local"))
                .andReturn();
        long id = read(r).get("id").asLong();
        login("new.cashier@test.local", "Cashier2026");

        mvc.perform(auth(get("/api/v1/users?role=CASHIER"), admin)).andExpect(jsonPath("$.totalItems").value(2));

        mvc.perform(auth(patch("/api/v1/users/" + id), admin).content(body(Map.of("enabled", false))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(body(Map.of("email", "new.cashier@test.local", "password", "Cashier2026"))))
                .andExpect(status().isUnauthorized());

        mvc.perform(auth(delete("/api/v1/users/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/v1/users/" + id), admin)).andExpect(status().isNotFound());
    }

    @Test
    void adminCannotLockHimselfOut() throws Exception {
        String admin = adminToken();
        long me = read(mvc.perform(auth(get("/api/v1/auth/me"), admin)).andReturn()).get("id").asLong();
        mvc.perform(auth(patch("/api/v1/users/" + me), admin).content(body(Map.of("role", "CASHIER"))))
                .andExpect(status().isConflict());
        mvc.perform(auth(delete("/api/v1/users/" + me), admin)).andExpect(status().isConflict());
    }

    @Test
    void onlyAdminSeesUsersAndAudit() throws Exception {
        String cashier = cashierToken();
        mvc.perform(auth(get("/api/v1/users"), cashier)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/v1/audit-log"), cashier))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void changesAreWrittenToAuditLog() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        long bid = createBooking(cashier, pid, 5, 23);
        mvc.perform(auth(patch("/api/v1/bookings/" + bid + "/status"), cashier)
                .content(body(Map.of("status", "CONFIRMED")))).andExpect(status().isOk());

        mvc.perform(auth(get("/api/v1/audit-log?entityType=booking&entityId=" + bid), adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].action").value("STATUS_CHANGE"))
                .andExpect(jsonPath("$.items[0].userEmail").value(CASHIER))
                .andExpect(jsonPath("$.items[1].action").value("CREATE"));
    }

    @Test
    void statisticsForStaffOnly() throws Exception {
        String cashier = cashierToken();
        long pid = createPassenger(cashier, "4501 123456", "p@mail.ru");
        createBooking(cashier, pid, 5, 23);
        mvc.perform(auth(get("/api/v1/statistics"), cashier))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPassengers").value(1))
                .andExpect(jsonPath("$.totalBookings").value(1))
                .andExpect(jsonPath("$.activeBookings").value(1));
        String passenger = registerPassenger("orlov@mail.ru", "4510 654321");
        mvc.perform(auth(get("/api/v1/statistics"), passenger)).andExpect(status().isForbidden());
    }
}
