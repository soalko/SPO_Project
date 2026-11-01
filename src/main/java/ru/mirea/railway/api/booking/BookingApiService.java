package ru.mirea.railway.api.booking;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.railway.api.audit.AuditService;
import ru.mirea.railway.api.common.ForbiddenException;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;
import ru.mirea.railway.api.security.CurrentUser;
import ru.mirea.railway.exception.BusinessException;
import ru.mirea.railway.exception.ValidationException;
import ru.mirea.railway.model.Booking;
import ru.mirea.railway.model.BookingStatus;
import ru.mirea.railway.service.BookingService;

import java.time.LocalDate;

/**
 * Сценарии API над бронями: права на объект, аудит, транзакции.
 * Бизнес-правила (свободное место, существующий пассажир, дата, цена,
 * допустимые переходы статусов) — в доменном {@link BookingService}.
 */
@Service
public class BookingApiService {

    private final BookingService bookings;
    private final BookingQueryRepository query;
    private final AuditService audit;

    public BookingApiService(BookingService bookings, BookingQueryRepository query, AuditService audit) {
        this.bookings = bookings;
        this.query = query;
        this.audit = audit;
    }

    /** Пассажир всегда получает только свои брони, независимо от переданного фильтра. */
    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> list(BookingFilter filter, PageQuery page, CurrentUser user) {
        if (filter.dateFrom() != null && filter.dateTo() != null && filter.dateFrom().isAfter(filter.dateTo())) {
            throw new ValidationException("dateFrom", "дата «с» не может быть позже даты «по».");
        }
        BookingFilter effective = filter;
        if (user.isPassenger()) {
            if (user.passengerId() == null) {
                return PageResponse.empty(page);
            }
            effective = filter.withPassengerId(user.passengerId());
        }
        return PageResponse.of(query.search(effective, page).stream()
                .map(r -> BookingResponse.from(r.booking(), r.passengerFullName())).toList(),
                page, query.count(effective));
    }

    @Transactional(readOnly = true)
    public BookingResponse get(long id, CurrentUser user) {
        Booking b = bookings.findById(id);
        requireOwner(b, user);
        return toResponse(b);
    }

    @Transactional
    public BookingResponse create(BookingRequest req, CurrentUser user) {
        Long passengerId = req.passengerId();
        if (user.isPassenger()) {
            if (user.passengerId() == null) {
                throw new ForbiddenException("К учётной записи не привязан профиль пассажира");
            }
            passengerId = user.passengerId();
        }
        Booking created = bookings.create(req.toModel(null, passengerId, BookingStatus.CREATED));
        audit.log(user, AuditService.CREATE, AuditService.BOOKING, created.getId(), describe(created));
        return toResponse(bookings.findById(created.getId()));
    }

    @Transactional
    public BookingResponse update(long id, BookingRequest req, CurrentUser user) {
        Booking existing = bookings.findById(id);
        BookingStatus status = req.status() == null ? existing.getStatus() : req.status();
        bookings.update(req.toModel(id, req.passengerId(), status));
        Booking updated = bookings.findById(id);
        audit.log(user, AuditService.UPDATE, AuditService.BOOKING, id, describe(updated));
        return toResponse(updated);
    }

    /**
     * Смена статуса по жизненному циклу брони. Пассажир может только отменить
     * свою бронь; подтверждение, оплата и завершение — действия кассира.
     */
    @Transactional
    public BookingResponse changeStatus(long id, BookingStatus status, CurrentUser user) {
        Booking b = bookings.findById(id);
        requireOwner(b, user);
        if (user.isPassenger() && status != BookingStatus.CANCELLED) {
            throw new ForbiddenException("Пассажир может только отменить свою бронь");
        }
        BookingStatus from = b.getStatus();
        bookings.changeStatus(id, status);
        audit.log(user, AuditService.STATUS_CHANGE, AuditService.BOOKING, id, from + " → " + status);
        return toResponse(bookings.findById(id));
    }

    @Transactional
    public void delete(long id, CurrentUser user) {
        Booking b = bookings.findById(id);
        bookings.delete(id);
        audit.log(user, AuditService.DELETE, AuditService.BOOKING, id, describe(b));
    }

    @Transactional(readOnly = true)
    public SeatAvailabilityResponse seatAvailability(String trainNumber, int wagon, int seat, LocalDate date) {
        if (trainNumber == null || trainNumber.isBlank()) {
            throw new BusinessException("Укажите номер поезда");
        }
        boolean taken = bookings.isSeatTaken(trainNumber.trim(), wagon, seat, date);
        return new SeatAvailabilityResponse(trainNumber.trim(), wagon, seat, date, !taken);
    }

    private static void requireOwner(Booking b, CurrentUser user) {
        if (user.isPassenger() && !b.getPassengerId().equals(user.passengerId())) {
            throw new ForbiddenException("Нет доступа к брони другого пассажира");
        }
    }

    private BookingResponse toResponse(Booking b) {
        return BookingResponse.from(b, query.passengerFullName(b.getPassengerId()));
    }

    private static String describe(Booking b) {
        return String.format("поезд %s, %s, вагон %d, место %d, %s", b.getTrainNumber(), b.getDepartureDate(),
                b.getWagonNumber(), b.getSeatNumber(), b.getStatus().name());
    }
}
