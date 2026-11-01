package ru.mirea.railway.api.common;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.function.Function;

/**
 * Страница коллекции с метаданными пагинации.
 *
 * @param items      элементы страницы
 * @param page       номер страницы, начиная с 0
 * @param size       размер страницы
 * @param totalItems всего элементов
 * @param totalPages всего страниц
 * @param <T>        тип элемента
 */
@Schema(description = "Страница коллекции")
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <T> PageResponse<T> of(List<T> items, PageQuery query, long total) {
        int pages = (int) ((total + query.size() - 1) / query.size());
        return new PageResponse<>(List.copyOf(items), query.page(), query.size(), total, pages);
    }

    public static <T> PageResponse<T> empty(PageQuery query) {
        return new PageResponse<>(List.of(), query.page(), query.size(), 0, 0);
    }

    public <R> PageResponse<R> map(Function<T, R> mapper) {
        return new PageResponse<>(items.stream().map(mapper).toList(), page, size, totalItems, totalPages);
    }
}
