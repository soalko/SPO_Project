package ru.mirea.railway.api.user;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.railway.api.audit.AuditService;
import ru.mirea.railway.api.auth.RefreshTokenRepository;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;
import ru.mirea.railway.api.security.CurrentUser;
import ru.mirea.railway.exception.ConflictException;
import ru.mirea.railway.exception.EntityNotFoundException;
import ru.mirea.railway.exception.ValidationException;
import ru.mirea.railway.repository.PassengerRepository;

import java.util.Locale;
import java.util.Map;

/** Управление учётными записями (только ADMIN) и создание служебных записей. */
@Service
public class UserService {

    /** Поля сортировки списка пользователей. */
    public static final Map<String, String> SORT_FIELDS = Map.of(
            "id", "id", "email", "email", "role", "role", "createdAt", "created_at");

    private final UserRepository users;
    private final PassengerRepository passengers;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final RefreshTokenRepository sessions;

    public UserService(UserRepository users, PassengerRepository passengers,
                       PasswordEncoder passwordEncoder, AuditService audit, RefreshTokenRepository sessions) {
        this.sessions = sessions;
        this.users = users;
        this.passengers = passengers;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Role role, PageQuery page) {
        return PageResponse.of(users.findPage(role, page).stream().map(UserResponse::from).toList(),
                page, users.count(role));
    }

    @Transactional(readOnly = true)
    public AppUser get(long id) {
        return users.findById(id).orElseThrow(() -> new EntityNotFoundException("Пользователь", id));
    }

    @Transactional
    public AppUser create(CreateUserRequest req, CurrentUser actor) {
        String email = normalizeEmail(req.email());
        requireEmailFree(email);
        requirePassengerLink(req.role(), req.passengerId());
        long id = users.insert(email, passwordEncoder.encode(req.password()), req.role(), req.passengerId());
        audit.log(actor, AuditService.CREATE, AuditService.USER, id, "роль " + req.role());
        return get(id);
    }

    @Transactional
    public AppUser update(long id, UpdateUserRequest req, CurrentUser actor) {
        AppUser u = get(id);
        Role role = req.role() == null ? u.role() : req.role();
        boolean enabled = req.enabled() == null ? u.enabled() : req.enabled();
        Long passengerId = req.passengerId() == null ? u.passengerId() : req.passengerId();
        if (id == actor.id() && (role != Role.ADMIN || !enabled)) {
            throw new ConflictException("role", "нельзя снять роль администратора или заблокировать самого себя.");
        }
        requirePassengerLink(role, passengerId);
        users.update(id, role, enabled, passengerId);
        if (!enabled || role != u.role() || !java.util.Objects.equals(passengerId, u.passengerId())) {
            sessions.revokeAllForUser(id);
        }
        audit.log(actor, AuditService.UPDATE, AuditService.USER, id,
                "роль " + role + ", активен: " + enabled);
        return get(id);
    }

    @Transactional
    public void delete(long id, CurrentUser actor) {
        get(id);
        if (id == actor.id()) {
            throw new ConflictException("id", "нельзя удалить собственную учётную запись.");
        }
        users.delete(id);
        audit.log(actor, AuditService.DELETE, AuditService.USER, id, null);
    }

    /**
     * Создаёт служебную запись, если логин свободен.
     *
     * @return true, если запись создана
     */
    @Transactional
    public boolean createIfAbsent(String email, String password, Role role) {
        String normalized = normalizeEmail(email);
        if (users.existsByEmail(normalized)) {
            return false;
        }
        if (role == Role.PASSENGER) {
            throw new IllegalArgumentException("Служебная запись не может иметь роль PASSENGER");
        }
        users.insert(normalized, passwordEncoder.encode(password), role, null);
        return true;
    }

    private void requireEmailFree(String email) {
        if (users.existsByEmail(email)) {
            throw new ConflictException("email", "пользователь с адресом " + email + " уже существует.");
        }
    }

    private void requirePassengerLink(Role role, Long passengerId) {
        if (role == Role.PASSENGER && passengerId == null) {
            throw new ValidationException("passengerId", "для роли PASSENGER укажите профиль пассажира.");
        }
        if (passengerId != null && !passengers.existsById(passengerId)) {
            throw new ValidationException("passengerId", "пассажир с ID=" + passengerId + " не найден.");
        }
    }
}
