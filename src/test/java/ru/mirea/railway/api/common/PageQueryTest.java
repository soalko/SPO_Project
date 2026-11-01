package ru.mirea.railway.api.common;

import org.junit.jupiter.api.Test;
import ru.mirea.railway.exception.ValidationException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Пагинация и белый список сортировки (защита ORDER BY от инъекций). */
class PageQueryTest {

    private static final Map<String, String> FIELDS = Map.of("price", "b.price", "id", "b.id");

    @Test
    void defaultsAndOrder() {
        PageQuery q = PageQuery.of(null, null, null, FIELDS, "id");
        assertThat(q.page()).isZero();
        assertThat(q.size()).isEqualTo(PageQuery.DEFAULT_SIZE);
        assertThat(PageQuery.of(2, 10, "price,desc", FIELDS, "id").orderBy("b.id"))
                .isEqualTo(" ORDER BY b.price DESC, b.id ASC");
        assertThat(PageQuery.of(2, 10, null, FIELDS, "id").offset()).isEqualTo(20);
    }

    @Test
    void unknownSortFieldIsRejected() {
        assertThatThrownBy(() -> PageQuery.of(0, 10, "price; DROP TABLE bookings", FIELDS, "id"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void sizeLimits() {
        assertThatThrownBy(() -> PageQuery.of(0, 0, null, FIELDS, "id")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> PageQuery.of(0, 101, null, FIELDS, "id")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> PageQuery.of(-1, 10, null, FIELDS, "id")).isInstanceOf(ValidationException.class);
    }

    @Test
    void likePatternEscapesWildcards() {
        assertThat(SqlLike.contains(" 50%_off ")).isEqualTo("%50\\%\\_off%");
    }
}
