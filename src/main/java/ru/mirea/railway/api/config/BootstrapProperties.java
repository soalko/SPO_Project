package ru.mirea.railway.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Служебные учётные записи, создаваемые при первом запуске
 * (администратор, кассир). Пароли задаются вне репозитория.
 *
 * @param users список учётных записей
 */
@ConfigurationProperties(prefix = "app.bootstrap")
public record BootstrapProperties(List<BootstrapUser> users) {

    public BootstrapProperties {
        users = users == null ? List.of() : List.copyOf(users);
    }

    /**
     * Учётная запись для начального создания.
     *
     * @param email    логин
     * @param password пароль
     * @param role     роль (ADMIN или CASHIER)
     */
    public record BootstrapUser(String email, String password, String role) {
    }
}
