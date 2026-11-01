package ru.mirea.railway.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Точка входа REST API системы бронирования железнодорожных билетов.
 *
 * <p>Монолит: контроллеры → сервисы API (права доступа, аудит) →
 * доменные сервисы с бизнес-правилами (общие с десктопным клиентом) →
 * JDBC-репозитории → PostgreSQL.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@SuppressWarnings("checkstyle:HideUtilityClassConstructor") // Spring создаёт экземпляр класса конфигурации
public class RailwayApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(RailwayApiApplication.class, args);
    }
}
