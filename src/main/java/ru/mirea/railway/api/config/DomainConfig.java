package ru.mirea.railway.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import ru.mirea.railway.exception.DatabaseException;
import ru.mirea.railway.repository.BookingRepository;
import ru.mirea.railway.repository.PassengerRepository;
import ru.mirea.railway.repository.impl.BookingRepositoryJdbc;
import ru.mirea.railway.repository.impl.PassengerRepositoryJdbc;
import ru.mirea.railway.service.BookingService;
import ru.mirea.railway.service.PassengerService;
import ru.mirea.railway.service.StatisticsService;
import ru.mirea.railway.util.ConnectionProvider;

import javax.sql.DataSource;
import java.sql.SQLException;

/**
 * Подключает доменный слой этапа 1 (бизнес-правила и JDBC-репозитории)
 * к REST API. Правила реализованы один раз и общие для десктопа и API.
 */
@Configuration
public class DomainConfig {

    /**
     * Соединения берутся из пула HikariCP. Прокси делает их участниками
     * транзакций Spring: проверка места и вставка брони идут в одной транзакции.
     */
    @Bean
    public ConnectionProvider connectionProvider(DataSource dataSource) {
        DataSource txAware = new TransactionAwareDataSourceProxy(dataSource);
        return () -> {
            try {
                return txAware.getConnection();
            } catch (SQLException e) {
                throw new DatabaseException("Не удалось получить соединение с БД", e);
            }
        };
    }

    @Bean
    public PassengerRepository passengerRepository(ConnectionProvider connectionProvider) {
        return new PassengerRepositoryJdbc(connectionProvider);
    }

    @Bean
    public BookingRepository bookingRepository(ConnectionProvider connectionProvider) {
        return new BookingRepositoryJdbc(connectionProvider);
    }

    @Bean
    public PassengerService passengerService(PassengerRepository passengerRepository) {
        return new PassengerService(passengerRepository);
    }

    @Bean
    public BookingService bookingService(BookingRepository bookingRepository,
                                         PassengerRepository passengerRepository) {
        return new BookingService(bookingRepository, passengerRepository);
    }

    @Bean
    public StatisticsService statisticsService(BookingRepository bookingRepository,
                                               PassengerRepository passengerRepository) {
        return new StatisticsService(bookingRepository, passengerRepository);
    }
}
