package ru.mirea.railway.api.passenger;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.railway.api.audit.AuditService;
import ru.mirea.railway.api.common.ForbiddenException;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;
import ru.mirea.railway.api.security.CurrentUser;
import ru.mirea.railway.model.Passenger;
import ru.mirea.railway.service.PassengerService;

/**
 * Сценарии API над пассажирами: проверка прав на объект и аудит.
 * Бизнес-правила (формат полей, уникальность паспорта и email) —
 * в доменном {@link PassengerService}.
 */
@Service
public class PassengerApiService {

    private final PassengerService passengers;
    private final PassengerQueryRepository query;
    private final AuditService audit;

    public PassengerApiService(PassengerService passengers, PassengerQueryRepository query, AuditService audit) {
        this.passengers = passengers;
        this.query = query;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<PassengerResponse> list(String search, PageQuery page) {
        return PageResponse.of(query.search(search, page).stream().map(PassengerResponse::from).toList(),
                page, query.count(search));
    }

    @Transactional(readOnly = true)
    public PassengerResponse get(long id, CurrentUser user) {
        requireAccess(id, user);
        return PassengerResponse.from(passengers.findById(id));
    }

    @Transactional
    public PassengerResponse create(PassengerRequest req, CurrentUser user) {
        Passenger created = passengers.create(req.toModel(null));
        audit.log(user, AuditService.CREATE, AuditService.PASSENGER, created.getId(), created.getFullName());
        return PassengerResponse.from(created);
    }

    @Transactional
    public PassengerResponse update(long id, PassengerRequest req, CurrentUser user) {
        requireAccess(id, user);
        passengers.update(req.toModel(id));
        audit.log(user, AuditService.UPDATE, AuditService.PASSENGER, id, null);
        return PassengerResponse.from(passengers.findById(id));
    }

    /** Удаление пассажира удаляет и его брони (ON DELETE CASCADE). */
    @Transactional
    public void delete(long id, CurrentUser user) {
        Passenger p = passengers.findById(id);
        passengers.delete(id);
        audit.log(user, AuditService.DELETE, AuditService.PASSENGER, id, p.getFullName());
    }

    /**
     * Авторизация по объекту (защита от BOLA): пассажир видит и меняет
     * только собственный профиль, сотрудники — любой.
     */
    public static void requireAccess(long passengerId, CurrentUser user) {
        if (user.isPassenger() && (user.passengerId() == null || user.passengerId() != passengerId)) {
            throw new ForbiddenException("Нет доступа к данным другого пассажира");
        }
    }
}
