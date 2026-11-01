package ru.mirea.railway.api.audit;

import org.springframework.stereotype.Service;
import ru.mirea.railway.api.security.CurrentUser;

/** Запись действий пользователей в журнал аудита. Пароли и токены не журналируются. */
@Service
public class AuditService {

    public static final String CREATE = "CREATE";
    public static final String UPDATE = "UPDATE";
    public static final String DELETE = "DELETE";
    public static final String STATUS_CHANGE = "STATUS_CHANGE";
    public static final String REGISTER = "REGISTER";
    public static final String PASSWORD_CHANGE = "PASSWORD_CHANGE";

    public static final String PASSENGER = "PASSENGER";
    public static final String BOOKING = "BOOKING";
    public static final String USER = "USER";

    private static final int MAX_DETAILS = 500;

    private final AuditRepository repository;

    public AuditService(AuditRepository repository) {
        this.repository = repository;
    }

    public void log(CurrentUser actor, String action, String entityType, Long entityId, String details) {
        String d = details != null && details.length() > MAX_DETAILS ? details.substring(0, MAX_DETAILS) : details;
        repository.insert(actor == null ? null : actor.id(), actor == null ? null : actor.email(),
                action, entityType, entityId, d);
    }
}
