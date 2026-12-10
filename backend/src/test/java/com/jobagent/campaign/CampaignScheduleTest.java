package com.jobagent.campaign;

import com.jobagent.campaign.CampaignSchedule.Frequency;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CampaignScheduleTest {
    private static final ZoneId CASA = ZoneId.of("Africa/Casablanca");

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(CASA).toInstant();
    }

    private static CampaignSchedule daily(String... times) {
        return new CampaignSchedule(Frequency.DAILY, java.util.Arrays.stream(times).map(LocalTime::parse).toList(), List.of(), CASA.getId());
    }

    @Test
    void plusieurs_recherches_par_jour_dans_le_fuseau_de_l_utilisateur() {
        var s = daily("18:00", "09:00");
        assertThat(s.nextRun(at("2026-12-09T08:00"), null, null)).contains(at("2026-12-09T09:00"));
        assertThat(s.nextRun(at("2026-12-09T09:00"), null, null)).contains(at("2026-12-09T18:00"));
        assertThat(s.nextRun(at("2026-12-09T19:00"), null, null)).contains(at("2026-12-10T09:00"));
    }

    @Test
    void jours_specifiques_et_hebdomadaire() {
        // 2026-12-09 est un mercredi
        var s = new CampaignSchedule(Frequency.WEEKLY, List.of(LocalTime.of(8, 30)), List.of(DayOfWeek.MONDAY), CASA.getId());
        assertThat(s.nextRun(at("2026-12-09T10:00"), null, null)).contains(at("2026-12-14T08:30"));
        assertThat(s.problem()).isNull();
        assertThat(new CampaignSchedule(Frequency.WEEKLY, List.of(LocalTime.NOON), List.of(), "UTC").problem()).contains("jour");
    }

    @Test
    void date_de_debut_et_date_de_fin_incluse_T17() {
        var s = daily("09:00");
        LocalDate start = LocalDate.parse("2026-12-20");
        assertThat(s.nextRun(at("2026-12-09T10:00"), start, null)).contains(at("2026-12-20T09:00"));
        LocalDate end = LocalDate.parse("2026-12-09");
        assertThat(s.nextRun(at("2026-12-09T08:00"), null, end)).contains(at("2026-12-09T09:00"));
        assertThat(s.nextRun(at("2026-12-09T10:00"), null, end)).isEmpty();
    }

    @Test
    void manuelle_ou_incoherente() {
        assertThat(new CampaignSchedule(Frequency.MANUAL, List.of(), List.of(), "UTC").nextRun(Instant.now(), null, null)).isEmpty();
        assertThat(daily().problem()).contains("horaire");
        assertThat(daily("09:00", "09:30").problem()).contains("une heure");
        assertThat(new CampaignSchedule(Frequency.DAILY, List.of(LocalTime.NOON), List.of(), "Mars/Olympus").problem()).contains("fuseau");
    }
}
