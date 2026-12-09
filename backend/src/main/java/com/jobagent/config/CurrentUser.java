package com.jobagent.config;

import com.jobagent.common.ApiException;
import com.jobagent.common.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class CurrentUser {
    private CurrentUser() {}

    public static AuthUser get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser u) return u;
        throw new ApiException(ErrorCode.UNAUTHENTICATED, "Authentification requise");
    }

    public static UUID id() { return get().id(); }
}
