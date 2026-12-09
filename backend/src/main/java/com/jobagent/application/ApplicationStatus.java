package com.jobagent.application;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Cycle de vie d'un dossier. "Detectee" correspond a une offre scoree sans dossier (Match).
 * Les transitions autorisees sont centralisees ici ; toute transition est journalisee.
 */
public enum ApplicationStatus {
    SELECTED, GENERATING, DRAFT, PENDING_APPROVAL, APPROVED, SENDING, SENT, REPLIED, INTERVIEW, REJECTED, CLOSED,
    BLOCKED, EXPIRED, FAILED, TO_VERIFY;

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> NEXT = Map.ofEntries(
            Map.entry(SELECTED, EnumSet.of(GENERATING, BLOCKED, EXPIRED, CLOSED)),
            Map.entry(GENERATING, EnumSet.of(DRAFT, PENDING_APPROVAL, FAILED, BLOCKED, CLOSED)),
            Map.entry(DRAFT, EnumSet.of(GENERATING, PENDING_APPROVAL, BLOCKED, EXPIRED, CLOSED)),
            Map.entry(PENDING_APPROVAL, EnumSet.of(GENERATING, DRAFT, APPROVED, BLOCKED, EXPIRED, CLOSED)),
            Map.entry(APPROVED, EnumSet.of(SENDING, DRAFT, PENDING_APPROVAL, GENERATING, BLOCKED, EXPIRED, CLOSED)),
            Map.entry(SENDING, EnumSet.of(SENT, FAILED, TO_VERIFY)),
            Map.entry(TO_VERIFY, EnumSet.of(SENT, FAILED)),
            Map.entry(FAILED, EnumSet.of(SENDING, GENERATING, DRAFT, PENDING_APPROVAL, CLOSED)),
            Map.entry(SENT, EnumSet.of(REPLIED, INTERVIEW, REJECTED, CLOSED)),
            Map.entry(REPLIED, EnumSet.of(INTERVIEW, REJECTED, CLOSED)),
            Map.entry(INTERVIEW, EnumSet.of(REPLIED, REJECTED, CLOSED)),
            Map.entry(REJECTED, EnumSet.of(CLOSED)),
            Map.entry(BLOCKED, EnumSet.of(CLOSED, DRAFT)),
            Map.entry(EXPIRED, EnumSet.of(CLOSED)),
            Map.entry(CLOSED, EnumSet.noneOf(ApplicationStatus.class)));

    /** Statuts qu'une correction manuelle (F12) peut imposer depuis un dossier deja envoye. */
    public static final Set<ApplicationStatus> MANUAL_TARGETS = EnumSet.of(SENT, REPLIED, INTERVIEW, REJECTED, CLOSED);

    /** Dossier modifiable par l'utilisatrice. */
    public static final Set<ApplicationStatus> EDITABLE = EnumSet.of(DRAFT, PENDING_APPROVAL, APPROVED, FAILED, BLOCKED);

    public boolean canMoveTo(ApplicationStatus target) {
        return NEXT.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isSentOrLater() {
        return this == SENT || this == REPLIED || this == INTERVIEW || this == REJECTED;
    }
}
