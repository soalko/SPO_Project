package ru.mirea.railway.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.mirea.railway.exception.ValidationException;
import ru.mirea.railway.model.Passenger;
import ru.mirea.railway.support.TestData;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Формат персональных данных пассажира. */
class PassengerValidatorTest {

    @Test
    void validPassengerPasses() {
        assertThatCode(() -> PassengerValidator.validate(TestData.passenger("4501 123456", "a@b.ru")))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"4501123456", "45 01 123456", "4501 12345", "abcd 123456"})
    void invalidPassportIsRejected(String passport) {
        Passenger p = TestData.passenger(passport, "a@b.ru");
        ValidationException e = catchThrowableOfType(ValidationException.class, () -> PassengerValidator.validate(p));
        assertThat(e.getErrors()).extracting(FieldError::field).containsExactly(PassengerValidator.PASSPORT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"89001112233", "+7900111223", "+7 900 111 22 33"})
    void invalidPhoneIsRejected(String phone) {
        Passenger p = TestData.passenger("4501 123456", "a@b.ru");
        p.setPhone(phone);
        ValidationException e = catchThrowableOfType(ValidationException.class, () -> PassengerValidator.validate(p));
        assertThat(e.getErrors()).extracting(FieldError::field).containsExactly(PassengerValidator.PHONE);
    }

    @Test
    void birthDateMustBeInPast() {
        Passenger p = TestData.passenger("4501 123456", "a@b.ru");
        p.setBirthDate(LocalDate.now());
        ValidationException e = catchThrowableOfType(ValidationException.class, () -> PassengerValidator.validate(p));
        assertThat(e.getErrors()).extracting(FieldError::field).containsExactly(PassengerValidator.BIRTH_DATE);
    }

    @Test
    void invalidEmailIsRejected() {
        Passenger p = TestData.passenger("4501 123456", "not-an-email");
        ValidationException e = catchThrowableOfType(ValidationException.class, () -> PassengerValidator.validate(p));
        assertThat(e.getErrors()).extracting(FieldError::field).containsExactly(PassengerValidator.EMAIL);
    }
}
