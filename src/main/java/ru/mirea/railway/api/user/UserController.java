package ru.mirea.railway.api.user;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;
import ru.mirea.railway.api.security.CurrentUser;

import java.net.URI;

/** Учётные записи пользователей. Доступно только администратору. */
@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Пользователи")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Список учётных записей с пагинацией и фильтром по роли")
    public ResponseEntity<PageResponse<UserResponse>> list(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort) {
        PageResponse<UserResponse> result = service.list(role,
                PageQuery.of(page, size, sort, UserService.SORT_FIELDS, "id"));
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(result.totalItems())).body(result);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Учётная запись по id")
    public UserResponse get(@PathVariable long id) {
        return UserResponse.from(service.get(id));
    }

    @PostMapping
    @Operation(summary = "Создать учётную запись (например, кассира)")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req,
                                               @AuthenticationPrincipal Jwt jwt) {
        UserResponse created = UserResponse.from(service.create(req, CurrentUser.from(jwt)));
        return ResponseEntity.created(URI.create("/api/v1/users/" + created.id()))
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(created);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Изменить роль, заблокировать/разблокировать, привязать пассажира")
    public UserResponse update(@PathVariable long id, @RequestBody UpdateUserRequest req,
                               @AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(service.update(id, req, CurrentUser.from(jwt)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить учётную запись")
    public ResponseEntity<Void> delete(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, CurrentUser.from(jwt));
        return ResponseEntity.noContent().build();
    }
}
