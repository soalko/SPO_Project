package ru.mirea.railway.api.common;

import ru.mirea.railway.exception.ValidationException;

import java.util.Locale;
import java.util.Map;

/**
 * Параметры пагинации и сортировки коллекции.
 * Сортировка разрешена только по полям из белого списка — имя колонки
 * никогда не попадает в SQL из запроса напрямую (защита от инъекций).
 *
 * @param page          номер страницы с 0
 * @param size          размер страницы (1..100)
 * @param orderByColumn колонка SQL для ORDER BY
 * @param descending    обратный порядок
 */
public record PageQuery(int page, int size, String orderByColumn, boolean descending) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    /**
     * Разбирает параметры запроса.
     *
     * @param page         номер страницы
     * @param size         размер страницы
     * @param sort         строка вида {@code field} или {@code field,desc}
     * @param allowed      разрешённые поля JSON → колонки SQL
     * @param defaultField поле сортировки по умолчанию
     */
    public static PageQuery of(Integer page, Integer size, String sort,
                               Map<String, String> allowed, String defaultField) {
        int p = page == null ? 0 : page;
        int s = size == null ? DEFAULT_SIZE : size;
        if (p < 0) {
            throw new ValidationException("page", "номер страницы не может быть отрицательным.");
        }
        if (s > 0 && p > Integer.MAX_VALUE / s) {
            throw new ValidationException("page", "слишком большой номер страницы.");
        }
        if (s < 1 || s > MAX_SIZE) {
            throw new ValidationException("size", "размер страницы должен быть от 1 до " + MAX_SIZE + ".");
        }
        String field = defaultField;
        boolean desc = false;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",", -1);
            if (parts.length > 2) {
                throw new ValidationException("sort", "укажите одно поле и направление сортировки.");
            }
            field = parts[0].trim();
            if (parts.length > 1) {
                String dir = parts[1].trim().toLowerCase(Locale.ROOT);
                if (!"asc".equals(dir) && !"desc".equals(dir)) {
                    throw new ValidationException("sort", "направление сортировки: asc или desc.");
                }
                desc = "desc".equals(dir);
            }
        }
        String column = allowed.get(field);
        if (column == null) {
            throw new ValidationException("sort", "сортировка возможна по полям: "
                    + String.join(", ", allowed.keySet()) + ".");
        }
        return new PageQuery(p, s, column, desc);
    }

    public int offset() {
        return page * size;
    }

    /** Фрагмент ORDER BY с вторичной сортировкой по id для стабильной пагинации. */
    public String orderBy(String idColumn) {
        return " ORDER BY " + orderByColumn + (descending ? " DESC" : " ASC") + ", " + idColumn + " ASC";
    }
}
