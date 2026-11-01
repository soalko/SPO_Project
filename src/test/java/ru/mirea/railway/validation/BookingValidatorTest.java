package ru.mirea.railway.validation;

import org.junit.jupiter.api.Test;
import ru.mirea.railway.exception.ValidationException;
import ru.mirea.railway.model.Booking;
import ru.mirea.railway.support.TestData;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Правила 3–5 и формат полей брони, включая граничные значения. */
class BookingValidatorTest {

    private static ValidationException errorsOf(Booking b) {
        try {
            BookingValidator.validate(b, true);
        } catch (ValidationException e) {
            return e;
        }
        throw new AssertionError("ожидалась ошибка валидации");
    }

    @Test
    void validBookingPasses() {
        assertThatCode(() -> BookingValidator.validate(TestData.booking(1L, 5, 23), true)).doesNotThrowAnyException();
    }

    @Test
    void departureInPastIsRejected() {
        Booking b = TestData.booking(1L, 5, 23);
        b.setDepartureDate(LocalDate.now().minusDays(1));
        assertThat(errorsOf(b).getErrors()).extracting(FieldError::field).containsExactly(BookingValidator.DATE);
    }

    @Test
    void departureMoreThanYearAheadIsRejected() {
        Booking b = TestData.booking(1L, 5, 23);
        b.setDepartureDate(LocalDate.now().plusDays(BookingValidator.MAX_DAYS_AHEAD + 1L));
        assertThat(errorsOf(b).getErrors()).extracting(FieldError::field).containsExactly(BookingValidator.DATE);
    }

    @Test
    void wagonAndSeatBounds() {
        assertThatCode(() -> BookingValidator.validate(TestData.booking(1L, 1, 1), true)).doesNotThrowAnyException();
        assertThatCode(() -> BookingValidator.validate(
                TestData.booking(1L, BookingValidator.MAX_WAGON, BookingValidator.MAX_SEAT), true))
                .doesNotThrowAnyException();
        assertThat(errorsOf(TestData.booking(1L, 0, 51)).getErrors()).extracting(FieldError::field)
                .containsExactlyInAnyOrder(BookingValidator.WAGON, BookingValidator.SEAT);
    }

    @Test
    void priceBounds() {
        Booking b = TestData.booking(1L, 5, 23);
        b.setPrice(new BigDecimal("999.99"));
        assertThat(errorsOf(b).getErrors()).extracting(FieldError::field).containsExactly(BookingValidator.PRICE);
        b.setPrice(BookingValidator.MIN_PRICE);
        assertThatCode(() -> BookingValidator.validate(b, true)).doesNotThrowAnyException();
    }

    @Test
    void trainNumberFormat() {
        Booking b = TestData.booking(1L, 5, 23);
        b.setTrainNumber("16A");
        assertThat(errorsOf(b).getErrors()).extracting(FieldError::field).containsExactly(BookingValidator.TRAIN);
    }

    @Test
    void sameStationsAreRejected() {
        Booking b = TestData.booking(1L, 5, 23);
        b.setRouteTo("москва");
        assertThat(errorsOf(b).getErrors()).extracting(FieldError::field).containsExactly(BookingValidator.TO);
    }

    @Test
    void allErrorsAreReportedAtOnce() {
        Booking b = new Booking(null, null, null, null, null, null, 0, 0, null, null);
        assertThatThrownBy(() -> BookingValidator.validate(b, true))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrors()).hasSizeGreaterThanOrEqualTo(9));
    }
}
