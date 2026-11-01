package ru.mirea.railway.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import ru.mirea.railway.api.user.Role;
import ru.mirea.railway.api.user.UserService;

/**
 * При старте создаёт служебные учётные записи из настроек, если их ещё нет.
 * Пароли в журнал не пишутся.
 */
@Component
public class BootstrapUsersRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(BootstrapUsersRunner.class);

    private final BootstrapProperties properties;
    private final UserService userService;

    public BootstrapUsersRunner(BootstrapProperties properties, UserService userService) {
        this.properties = properties;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (BootstrapProperties.BootstrapUser u : properties.users()) {
            Role role = Role.valueOf(u.role().trim().toUpperCase());
            if (userService.createIfAbsent(u.email(), u.password(), role)) {
                LOG.info("Создана служебная учётная запись {} с ролью {}", u.email(), role);
            }
        }
    }
}
