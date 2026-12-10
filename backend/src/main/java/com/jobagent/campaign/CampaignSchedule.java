package com.jobagent.campaign;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.*;
import java.util.*;

/**
 * Planification d'une campagne : manuelle, quotidienne (un ou plusieurs horaires, jours au choix)
 * ou hebdomadaire, dans le fuseau horaire de l'utilisateur. Les dates de debut et de fin sont portees
 * par la campagne (fin absente = duree illimitee).
 */
public record CampaignSchedule(@NotNull Frequency frequency,
                               @Size(max = 6) List<LocalTime> times,
                               @Size(max = 7) List<DayOfWeek> days,
                               @Size(max = 60) String timezone) {

    public enum Frequency { MANUAL, DAILY, WEEKLY }

    public static CampaignSchedule defaults(String timezone) {
        return new CampaignSchedule(Frequency.DAILY, List.of(LocalTime.of(9, 0)), List.of(), timezone);
    }

    /** Valeurs nettoyees : horaires tries a la minute, sans doublon ; fuseau valide (UTC sinon). */
    public CampaignSchedule normalized() {
        List<LocalTime> t = times == null ? List.of() : times.stream().filter(Objects::nonNull)
                .map(x -> x.withSecond(0).withNano(0)).distinct().sorted().toList();
        List<DayOfWeek> d = days == null ? List.of() : days.stream().filter(Objects::nonNull).distinct().sorted().toList();
        return new CampaignSchedule(frequency == null ? Frequency.MANUAL : frequency, t, d, zone().getId());
    }

    /** Message d'erreur lisible, ou null si la planification est coherente. */
    public String problem() {
        if (timezone != null && !timezone.isBlank()) {
            try { ZoneId.of(timezone); } catch (DateTimeException e) { return "fuseau horaire inconnu : " + timezone; }
        }
        if (frequency == Frequency.MANUAL) return null;
        if (times == null || times.isEmpty()) return "indiquez au moins un horaire de recherche";
        if (frequency == Frequency.WEEKLY && (days == null || days.isEmpty())) return "choisissez au moins un jour pour une recherche hebdomadaire";
        List<LocalTime> sorted = normalized().times();
        for (int i = 1; i < sorted.size(); i++) {
            if (Duration.between(sorted.get(i - 1), sorted.get(i)).toMinutes() < 60) {
                return "laissez au moins une heure entre deux recherches";
            }
        }
        return null;
    }

    public ZoneId zone() {
        try {
            return timezone == null || timezone.isBlank() ? ZoneOffset.UTC : ZoneId.of(timezone);
        } catch (DateTimeException e) {
            return ZoneOffset.UTC;
        }
    }

    /**
     * Prochaine execution strictement apres {@code after}, en respectant la date de debut et la date de fin
     * (incluse). Vide pour une campagne manuelle ou dont la periode est terminee.
     */
    public Optional<Instant> nextRun(Instant after, LocalDate startsOn, LocalDate endsOn) {
        CampaignSchedule s = normalized();
        if (s.frequency() == Frequency.MANUAL || s.times().isEmpty()) return Optional.empty();
        ZoneId zone = s.zone();
        LocalDate day = after.atZone(zone).toLocalDate();
        if (startsOn != null && startsOn.isAfter(day)) day = startsOn;
        Set<DayOfWeek> allowed = s.days().isEmpty() ? EnumSet.allOf(DayOfWeek.class) : EnumSet.copyOf(s.days());
        for (int i = 0; i < 8; i++, day = day.plusDays(1)) {
            if (endsOn != null && day.isAfter(endsOn)) return Optional.empty();
            if (!allowed.contains(day.getDayOfWeek())) continue;
            for (LocalTime t : s.times()) {
                Instant candidate = ZonedDateTime.of(day, t, zone).toInstant();
                if (candidate.isAfter(after)) return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
}
