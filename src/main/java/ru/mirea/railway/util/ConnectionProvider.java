package ru.mirea.railway.util;

import java.sql.Connection;

/**
 * Источник JDBC-соединений для репозиториев.
 *
 * <p>Десктопный клиент получает соединения через {@link DatabaseManager},
 * REST API — из пула соединений Spring (HikariCP). Благодаря этому
 * SQL-запросы и бизнес-правила написаны один раз и общие для обоих клиентов.
 */
@FunctionalInterface
public interface ConnectionProvider {

    /**
     * Возвращает открытое соединение. Вызывающий код обязан закрыть его.
     *
     * @return соединение с БД
     */
    Connection getConnection();
}
