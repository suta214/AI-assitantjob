package com.jobagent.config;

import java.util.UUID;

/** Verifie qu'un compte existe toujours et reste actif (compte supprime = session invalide). */
public interface UserStatusChecker {
    boolean isActive(UUID userId);
}
