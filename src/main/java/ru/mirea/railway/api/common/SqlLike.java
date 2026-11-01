package ru.mirea.railway.api.common;

/** Безопасное построение шаблона для ILIKE: спецсимволы пользователя экранируются. */
public final class SqlLike {

    private SqlLike() {
    }

    /** Шаблон «содержит» для ILIKE ... ESCAPE '\'. */
    public static String contains(String value) {
        String escaped = value.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
