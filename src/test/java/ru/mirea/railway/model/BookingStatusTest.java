package ru.mirea.railway.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Правило 6: допустимые переходы статусов брони. */
class BookingStatusTest {

    @ParameterizedTest(name = "{0} → {1}: {2}")
    @CsvSource({
            "CREATED,   CONFIRMED, true",
            "CREATED,   CANCELLED, true",
            "CREATED,   PAID,      false",
            "CONFIRMED, PAID,      true",
            "CONFIRMED, CANCELLED, true",
            "CONFIRMED, COMPLETED, false",
            "PAID,      COMPLETED, true",
            "PAID,      CANCELLED, true",
            "PAID,      CREATED,   false",
            "COMPLETED, CANCELLED, false",
            "CANCELLED, CREATED,   false",
            "CANCELLED, PAID,      false",
            "CREATED,   CREATED,   false"
    })
    void transitions(BookingStatus from, BookingStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @Test
    void nullTargetIsNotAllowed() {
        assertThat(BookingStatus.CREATED.canTransitionTo(null)).isFalse();
    }

    @Test
    void parsesCaseInsensitive() {
        assertThat(BookingStatus.fromString(" paid ")).isEqualTo(BookingStatus.PAID);
    }

    @Test
    void rejectsUnknownStatus() {
        assertThatThrownBy(() -> BookingStatus.fromString("LOST"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Некорректный статус");
    }
}
