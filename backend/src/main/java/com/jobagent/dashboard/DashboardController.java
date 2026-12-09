package com.jobagent.dashboard;

import com.jobagent.config.CurrentUser;
import com.jobagent.job.JobDtos;
import com.jobagent.job.JobService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tableau de bord : uniquement des valeurs calculees sur les donnees reelles de l'utilisateur.
 * Aucune valeur d'exemple : une base vide affiche des zeros.
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    public record AgentState(String status, String mode, int dailySendQuota, int sentToday, int searchHour,
                             String timezone, int followUpDays, int activeFrom, int activeTo, Object lastRun,
                             Instant nextRunAt, String lastError) {}

    public record Dashboard(long offersDetected, long offersNew24h, long toValidate, long sent, long interviews,
                            long replies, double responseRate, AgentState agent, List<JobDtos.JobListItem> recentJobs,
                            List<Object> pendingApplications) {}

    private final JdbcTemplate jdbc;
    private final JobService jobs;

    public DashboardController(JdbcTemplate jdbc, JobService jobs) {
        this.jdbc = jdbc;
        this.jobs = jobs;
    }

    @GetMapping
    public Dashboard get() {
        UUID u = CurrentUser.id();
        Instant since = Instant.now().minus(24, ChronoUnit.HOURS);
        long detected = count("SELECT COUNT(*) FROM app.matches WHERE user_id = ?", u);
        long new24h = count("SELECT COUNT(*) FROM app.matches WHERE user_id = ? AND created_at >= ?", u, Timestamp.from(since));
        long toValidate = countStatus(u, "PENDING_APPROVAL", "DRAFT");
        long sent = countStatus(u, "SENT", "REPLIED", "INTERVIEW", "REJECTED", "CLOSED");
        long interviews = countStatus(u, "INTERVIEW");
        long replies = countStatus(u, "REPLIED", "INTERVIEW", "REJECTED");
        long sentToday = count("SELECT COUNT(*) FROM app.applications WHERE user_id = ? AND sent_at >= ?", u,
                Timestamp.from(Instant.now().truncatedTo(ChronoUnit.DAYS)));
        double rate = sent == 0 ? 0 : Math.round(1000.0 * replies / sent) / 10.0;
        // Les candidatures en attente seront servies par le module Candidatures (parcours vertical, L3).
        return new Dashboard(detected, new24h, toValidate, sent, interviews, replies, rate, agent(u, sentToday),
                jobs.recent(u, 5), List.of());
    }

    private AgentState agent(UUID u, long sentToday) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM app.agent_settings WHERE user_id = ?", u);
        if (rows.isEmpty()) {
            // Aucun agent configure : arrete, mode assiste par defaut (jamais d'envoi automatique implicite).
            return new AgentState("STOPPED", "ASSISTED", 0, (int) sentToday, 8, "UTC", 7, 8, 20, null, null, null);
        }
        Map<String, Object> r = rows.get(0);
        return new AgentState((String) r.get("status"), (String) r.get("mode"), num(r, "daily_send_quota"),
                (int) sentToday, num(r, "search_hour"), (String) r.get("timezone"), num(r, "follow_up_days"),
                num(r, "active_from"), num(r, "active_to"), null, null, (String) r.get("last_error"));
    }

    private static int num(Map<String, Object> r, String k) { return ((Number) r.get(k)).intValue(); }

    private long countStatus(UUID u, String... statuses) {
        String in = String.join(",", java.util.Collections.nCopies(statuses.length, "?"));
        Object[] args = new Object[statuses.length + 1];
        args[0] = u;
        System.arraycopy(statuses, 0, args, 1, statuses.length);
        return count("SELECT COUNT(*) FROM app.applications WHERE user_id = ? AND status IN (" + in + ")", args);
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }
}
