package ru.mirea.railway.api.booking;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;
import ru.mirea.railway.api.security.CurrentUser;
import ru.mirea.railway.model.BookingStatus;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/** Ресурс «Бронирования». */
@RestController
@RequestMapping("/api/v1/bookings")
@Tag(name = "Бронирования")
public class BookingController {

    private final BookingApiService service;

    public BookingController(BookingApiService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Список броней с фильтрами, пагинацией и сортировкой (пассажир видит только свои)")
    public ResponseEntity<PageResponse<BookingResponse>> list(
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) Long passengerId,
            @RequestParam(required = false) String trainNumber,
            @RequestParam(required = false) String routeFrom,
            @RequestParam(required = false) String routeTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @AuthenticationPrincipal Jwt jwt) {
        BookingFilter filter = new BookingFilter(status, passengerId, trainNumber, routeFrom, routeTo,
                dateFrom, dateTo);
        PageResponse<BookingResponse> result = service.list(filter,
                PageQuery.of(page, size, sort, BookingQueryRepository.SORT_FIELDS, "departureDate"),
                CurrentUser.from(jwt));
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(result.totalItems())).body(result);
    }

    @GetMapping("/occupied-seats")
    @Operation(summary = "Номера занятых мест в вагоне без данных пассажиров")
    public List<Integer> occupiedSeats(@RequestParam String trainNumber, @RequestParam int wagonNumber,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departureDate) {
        return service.occupiedSeats(trainNumber, wagonNumber, departureDate);
    }

    @GetMapping("/seat-availability")
    @Operation(summary = "Проверить, свободно ли место на поезд, вагон и дату")
    public SeatAvailabilityResponse seatAvailability(
            @RequestParam String trainNumber,
            @RequestParam int wagonNumber,
            @RequestParam int seatNumber,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departureDate) {
        return service.seatAvailability(trainNumber, wagonNumber, seatNumber, departureDate);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Бронь по id (пассажир — только своя)")
    public BookingResponse get(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return service.get(id, CurrentUser.from(jwt));
    }

    @PostMapping
    @Operation(summary = "Создать бронь (статус CREATED). Пассажир бронирует только на себя")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody BookingRequest req,
                                                  @AuthenticationPrincipal Jwt jwt) {
        BookingResponse created = service.create(req, CurrentUser.from(jwt));
        return ResponseEntity.created(URI.create("/api/v1/bookings/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CASHIER')")
    @Operation(summary = "Полностью обновить бронь (с проверкой места и перехода статуса)")
    public BookingResponse update(@PathVariable long id, @Valid @RequestBody BookingRequest req,
                                  @AuthenticationPrincipal Jwt jwt) {
        return service.update(id, req, CurrentUser.from(jwt));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Сменить статус: CREATED→CONFIRMED→PAID→COMPLETED, отмена из активных. "
            + "Пассажир — только отмена своей брони")
    public BookingResponse changeStatus(@PathVariable long id, @Valid @RequestBody StatusChangeRequest req,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.changeStatus(id, req.status(), CurrentUser.from(jwt));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Удалить бронь (обычно бронь отменяют, а не удаляют)")
    public ResponseEntity<Void> delete(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, CurrentUser.from(jwt));
        return ResponseEntity.noContent().build();
    }
}
