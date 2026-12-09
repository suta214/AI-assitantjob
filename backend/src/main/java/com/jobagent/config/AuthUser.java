package com.jobagent.config;

import java.util.UUID;

/** Principal authentifie (extrait du jeton de session). */
public record AuthUser(UUID id, String email, String role) {
    public boolean isAdmin() { return "ADMIN".equals(role); }
}
