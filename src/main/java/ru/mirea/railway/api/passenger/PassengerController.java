package ru.mirea.railway.api.passenger;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.api.booking.BookingApiService;
import ru.mirea.railway.api.booking.BookingFilter;
import ru.mirea.railway.api.booking.BookingQueryRepository;
import ru.mirea.railway.api.booking.BookingResponse;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;
import ru.mirea.railway.api.security.CurrentUser;

import java.net.URI;

/**
 * Ресурс «Пассажиры». Контроллер тонкий: принимает запрос, передаёт в сервис, оформляет ответ.
 */
@RestController
@RequestMapping("/api/v1/passengers")
@Tag(name = "Пассажиры")
public class PassengerController {

    private final PassengerApiService service;
    private final BookingApiService bookings;

    public PassengerController(PassengerApiService service, BookingApiService bookings) {
        this.service = service;
        this.bookings = bookings;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CASHIER')")
    @Operation(summary = "Список пассажиров: поиск по ФИО/email/паспорту, пагинация, сортировка")
    public ResponseEntity<PageResponse<PassengerResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort) {
        PageResponse<PassengerResponse> result = service.list(search,
                PageQuery.of(page, size, sort, PassengerQueryRepository.SORT_FIELDS, "id"));
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(result.totalItems())).body(result);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Пассажир по id (пассажир — только свой профиль)")
    public PassengerResponse get(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return service.get(id, CurrentUser.from(jwt));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CASHIER')")
    @Operation(summary = "Зарегистрировать пассажира в кассе")
    public ResponseEntity<PassengerResponse> create(@RequestBody PassengerRequest req,
                                                    @AuthenticationPrincipal Jwt jwt) {
        PassengerResponse created = service.create(req, CurrentUser.from(jwt));
        return ResponseEntity.created(URI.create("/api/v1/passengers/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Полностью обновить данные пассажира (пассажир — только свои)")
    public PassengerResponse update(@PathVariable long id, @RequestBody PassengerRequest req,
                                    @AuthenticationPrincipal Jwt jwt) {
        return service.update(id, req, CurrentUser.from(jwt));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Удалить пассажира вместе с его бронями")
    public ResponseEntity<Void> delete(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, CurrentUser.from(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/bookings")
    @Operation(summary = "Брони пассажира (пассажир — только свои)")
    public ResponseEntity<PageResponse<BookingResponse>> bookingsOf(
            @PathVariable long id,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal Jwt jwt) {
        CurrentUser user = CurrentUser.from(jwt);
        PassengerApiService.requireAccess(id, user);
        BookingFilter filter = new BookingFilter(null, id, null, null, null, null, null);
        PageResponse<BookingResponse> result = bookings.list(filter,
                PageQuery.of(page, size, sort, BookingQueryRepository.SORT_FIELDS, "departureDate"), user);
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(result.totalItems())).body(result);
    }
}
