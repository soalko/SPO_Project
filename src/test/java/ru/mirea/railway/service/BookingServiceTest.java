package ru.mirea.railway.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.mirea.railway.exception.ConflictException;
import ru.mirea.railway.exception.EntityNotFoundException;
import ru.mirea.railway.exception.ValidationException;
import ru.mirea.railway.model.Booking;
import ru.mirea.railway.model.BookingStatus;
import ru.mirea.railway.support.InMemoryBookingRepository;
import ru.mirea.railway.support.InMemoryPassengerRepository;
import ru.mirea.railway.support.TestData;
import ru.mirea.railway.validation.BookingValidator;
import ru.mirea.railway.validation.FieldError;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Бизнес-правила бронирования (каталог правил 1–6 из README). */
class BookingServiceTest {

    private BookingService service;
    private long passengerId;

    @BeforeEach
    void setUp() {
        InMemoryPassengerRepository passengers = new InMemoryPassengerRepository();
        passengerId = passengers.save(TestData.passenger("4501 123456", "a@b.ru")).getId();
        service = new BookingService(new InMemoryBookingRepository(), passengers);
    }

    @Test
    void createdBookingAlwaysStartsInCreatedStatus() {
        Booking b = TestData.booking(passengerId, 5, 23);
        b.setStatus(BookingStatus.PAID);
        assertThat(service.create(b).getStatus()).isEqualTo(BookingStatus.CREATED);
    }

    @Test
    void rule1BookingRequiresExistingPassenger() {
        assertThatThrownBy(() -> service.create(TestData.booking(999L, 5, 23)))
                .isInstanceOf(ValidationException.class)
                .extracting(e -> ((ValidationException) e).getErrors().get(0).field())
                .isEqualTo(BookingValidator.PASSENGER);
    }

    @Test
    void rule2SameSeatCannotBeSoldTwice() {
        service.create(TestData.booking(passengerId, 5, 23));
        assertThatThrownBy(() -> service.create(TestData.booking(passengerId, 5, 23)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже занято");
    }

    @Test
    void rule2SeatBecomesFreeAfterCancellation() {
        Booking first = service.create(TestData.booking(passengerId, 5, 23));
        service.changeStatus(first.getId(), BookingStatus.CANCELLED);
        assertThat(service.create(TestData.booking(passengerId, 5, 23)).getId()).isNotNull();
    }

    @Test
    void rule2OtherWagonIsFree() {
        service.create(TestData.booking(passengerId, 5, 23));
        assertThat(service.create(TestData.booking(passengerId, 6, 23)).getId()).isNotNull();
    }

    @Test
    void rule6PaidOnlyAfterConfirmed() {
        Booking b = service.create(TestData.booking(passengerId, 5, 23));
        assertThatThrownBy(() -> service.changeStatus(b.getId(), BookingStatus.PAID))
                .isInstanceOf(ConflictException.class);
        service.changeStatus(b.getId(), BookingStatus.CONFIRMED);
        service.changeStatus(b.getId(), BookingStatus.PAID);
        assertThat(service.findById(b.getId()).getStatus()).isEqualTo(BookingStatus.PAID);
    }

    @Test
    void rule6CancelledBookingIsFinal() {
        Booking b = service.create(TestData.booking(passengerId, 5, 23));
        service.changeStatus(b.getId(), BookingStatus.CANCELLED);
        assertThatThrownBy(() -> service.changeStatus(b.getId(), BookingStatus.CONFIRMED))
                .isInstanceOf(ConflictException.class)
                .satisfies(e -> assertThat(((ConflictException) e).getErrors())
                        .extracting(FieldError::field).containsExactly(BookingValidator.STATUS));
    }

    @Test
    void updateCannotJumpOverStatuses() {
        Booking b = service.create(TestData.booking(passengerId, 5, 23));
        Booking changed = service.findById(b.getId());
        changed.setStatus(BookingStatus.COMPLETED);
        assertThatThrownBy(() -> service.update(changed)).isInstanceOf(ConflictException.class);
    }

    @Test
    void missingBookingIsNotFound() {
        assertThatThrownBy(() -> service.findById(42L)).isInstanceOf(EntityNotFoundException.class);
        assertThatThrownBy(() -> service.delete(42L)).isInstanceOf(EntityNotFoundException.class);
    }
}
