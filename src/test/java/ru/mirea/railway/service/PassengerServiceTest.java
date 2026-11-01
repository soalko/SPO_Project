package ru.mirea.railway.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.mirea.railway.exception.ConflictException;
import ru.mirea.railway.model.Passenger;
import ru.mirea.railway.support.InMemoryPassengerRepository;
import ru.mirea.railway.support.TestData;
import ru.mirea.railway.validation.FieldError;
import ru.mirea.railway.validation.PassengerValidator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Уникальность паспорта и email пассажира. */
class PassengerServiceTest {

    private PassengerService service;

    @BeforeEach
    void setUp() {
        service = new PassengerService(new InMemoryPassengerRepository());
    }

    @Test
    void duplicatePassportAndEmailAreConflicts() {
        service.create(TestData.passenger("4501 123456", "a@b.ru"));
        ConflictException e = catchThrowableOfType(ConflictException.class,
                () -> service.create(TestData.passenger("4501 123456", "a@b.ru")));
        assertThat(e.getErrors()).extracting(FieldError::field)
                .containsExactlyInAnyOrder(PassengerValidator.PASSPORT, PassengerValidator.EMAIL);
    }

    @Test
    void passengerCanKeepOwnPassportOnUpdate() {
        Passenger p = service.create(TestData.passenger("4501 123456", "a@b.ru"));
        p.setPhone("+79990001122");
        assertThatCode(() -> service.update(p)).doesNotThrowAnyException();
    }
}
