package ru.mirea.railway.api.feedback;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.railway.api.common.PageQuery;
import ru.mirea.railway.api.common.PageResponse;
import ru.mirea.railway.api.security.CurrentUser;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/feedback")
@Tag(name = "Обратная связь")
public class FeedbackController {

    private final JdbcTemplate jdbc;

    public FeedbackController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Review(@Min(1) @Max(5) int rating, @NotBlank @Size(max = 500) String message) {}

    public record Entry(long id, int rating, String message, LocalDateTime createdAt) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Оставить оценку от 1 до 5 и комментарий")
    public void submit(@Valid @RequestBody Review review, @AuthenticationPrincipal Jwt jwt) {
        jdbc.update("INSERT INTO feedback (user_id, rating, message) VALUES (?, ?, ?)",
                CurrentUser.from(jwt).id(), review.rating(), review.message().strip());
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    @Operation(summary = "Отзывы, сначала последние (ADMIN)")
    public PageResponse<Entry> list(@RequestParam(required = false) Integer page,
                                    @RequestParam(required = false) Integer size) {
        PageQuery q = PageQuery.of(page, size, "id,desc", Map.of("id", "id"), "id");
        var rows = jdbc.query("SELECT id, rating, message, created_at FROM feedback ORDER BY id DESC LIMIT ? OFFSET ?",
                (rs, n) -> new Entry(rs.getLong(1), rs.getInt(2), rs.getString(3),
                        rs.getObject(4, LocalDateTime.class)), q.size(), q.offset());
        return PageResponse.of(rows, q, jdbc.queryForObject("SELECT count(*) FROM feedback", Long.class));
    }
}
