package com.jobagent.notification;

import com.jobagent.common.ApiException;
import com.jobagent.config.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Notifications de l'utilisateur courant (isolation stricte par user_id). */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    public record NotificationDto(UUID id, String type, String title, String body, String link, boolean read,
                                  Instant createdAt) {}

    private final JdbcTemplate jdbc;

    public NotificationController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    public List<NotificationDto> list(@RequestParam(defaultValue = "false") boolean unreadOnly) {
        return jdbc.query("""
                SELECT id, type, title, body, link, is_read, created_at FROM app.notifications
                WHERE user_id = ? AND (? = FALSE OR is_read = FALSE)
                ORDER BY created_at DESC LIMIT 200""",
                (rs, i) -> new NotificationDto(rs.getObject("id", UUID.class), rs.getString("type"),
                        rs.getString("title"), rs.getString("body"), rs.getString("link"), rs.getBoolean("is_read"),
                        rs.getTimestamp("created_at").toInstant()),
                CurrentUser.id(), unreadOnly);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable UUID id) {
        int n = jdbc.update("UPDATE app.notifications SET is_read = TRUE WHERE id = ? AND user_id = ?", id, CurrentUser.id());
        if (n == 0) throw ApiException.notFound("Notification");
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead() {
        jdbc.update("UPDATE app.notifications SET is_read = TRUE WHERE user_id = ? AND is_read = FALSE", CurrentUser.id());
    }
}
