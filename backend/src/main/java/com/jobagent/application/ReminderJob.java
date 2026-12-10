package com.jobagent.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Rappels automatiques (notifications dans l'application), un seul par evenement :
 * entretien dans les 24 h, date limite dans les 3 jours, relance conseillee (7 jours sans reponse).
 */
@Component
public class ReminderJob {
    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);
    private final JdbcTemplate jdbc;

    public ReminderJob(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Scheduled(initialDelayString = "${jobagent.reminders.initial-delay-ms:120000}",
            fixedDelayString = "${jobagent.reminders.interval-ms:900000}")
    public void tick() {
        try {
            run(Instant.now());
        } catch (RuntimeException e) {
            log.warn("Rappels non traites : {}", e.toString());
        }
    }

    /** Retourne le nombre de rappels crees. */
    public int run(Instant now) {
        int created = 0;
        for (var r : jdbc.queryForList("""
                SELECT a.user_id, a.id, a.interview_at, j.title FROM app.applications a JOIN app.job_offers j ON j.id = a.job_id
                WHERE a.interview_at BETWEEN ? AND ? AND a.status NOT IN ('REJECTED','CLOSED')""",
                Timestamp.from(now), Timestamp.from(now.plus(Duration.ofHours(24))))) {
            created += remind((UUID) r.get("user_id"), "interview:" + r.get("id") + ":" + r.get("interview_at"),
                    "Entretien dans moins de 24 h", "Entretien pour « " + r.get("title") + " ». Préparez-vous !",
                    "/applications/" + r.get("id"), now);
        }
        for (var r : jdbc.queryForList("""
                SELECT m.user_id, j.id AS job_id, j.title, j.deadline_at, a.id AS app_id FROM app.matches m
                JOIN app.job_offers j ON j.id = m.job_id
                LEFT JOIN app.applications a ON a.job_id = j.id AND a.user_id = m.user_id
                WHERE j.deadline_at BETWEEN ? AND ? AND m.decision <> 'BLOCKED'
                  AND (m.saved = TRUE OR (a.id IS NOT NULL AND a.status NOT IN ('SENT','REPLIED','INTERVIEW','REJECTED','CLOSED')))""",
                Timestamp.from(now), Timestamp.from(now.plus(Duration.ofDays(3))))) {
            Object app = r.get("app_id");
            created += remind((UUID) r.get("user_id"), "deadline:" + r.get("job_id"),
                    "Date limite dans moins de 3 jours", "« " + r.get("title") + " » : pensez à finaliser votre candidature.",
                    app == null ? "/jobs/" + r.get("job_id") : "/applications/" + app, now);
        }
        for (var r : jdbc.queryForList("""
                SELECT a.user_id, a.id, a.follow_up_count, j.title FROM app.applications a JOIN app.job_offers j ON j.id = a.job_id
                WHERE a.status = 'SENT' AND a.sent_at < ? AND a.last_message_at IS NULL AND a.follow_up_count < 2
                  AND (a.last_follow_up_at IS NULL OR a.last_follow_up_at < ?)""",
                Timestamp.from(now.minus(ApplicationService.FOLLOW_UP_AFTER)), Timestamp.from(now.minus(ApplicationService.FOLLOW_UP_AFTER)))) {
            created += remind((UUID) r.get("user_id"), "follow-up:" + r.get("id") + ":" + r.get("follow_up_count"),
                    "Relance conseillée", "Pas de réponse pour « " + r.get("title") + " » depuis 7 jours : une relance est prête à préparer.",
                    "/applications/" + r.get("id"), now);
        }
        return created;
    }

    private int remind(UUID userId, String key, String title, String body, String link, Instant now) {
        String k = key.length() > 200 ? key.substring(0, 200) : key;
        int inserted = jdbc.update("""
                INSERT INTO app.reminders_sent (user_id, reminder_key, created_at)
                SELECT ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM app.reminders_sent WHERE user_id = ? AND reminder_key = ?)""",
                userId, k, Timestamp.from(now), userId, k);
        if (inserted == 0) return 0;
        jdbc.update("INSERT INTO app.notifications (id, user_id, type, title, body, link, is_read, created_at) VALUES (?,?,?,?,?,?,FALSE,?)",
                UUID.randomUUID(), userId, "REMINDER", title, body, link, Timestamp.from(now));
        return 1;
    }
}
