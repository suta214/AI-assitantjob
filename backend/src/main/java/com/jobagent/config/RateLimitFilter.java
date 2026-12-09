package com.jobagent.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobagent.common.ErrorCode;
import com.jobagent.common.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limitation de debit simple en memoire (fenetre fixe d'une minute) :
 * stricte sur l'authentification, large sur le reste de l'API.
 */
public class RateLimitFilter extends OncePerRequestFilter {
    private record Window(long minute, AtomicInteger count) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final ObjectMapper mapper;
    private final int authPerMinute;
    private final int apiPerMinute;

    public RateLimitFilter(ObjectMapper mapper, int authPerMinute, int apiPerMinute) {
        this.mapper = mapper;
        this.authPerMinute = authPerMinute;
        this.apiPerMinute = apiPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        boolean auth = uri.startsWith("/api/auth/") && "POST".equals(request.getMethod());
        String bucket = (auth ? "auth:" : "api:") + request.getRemoteAddr();
        long minute = System.currentTimeMillis() / 60_000;
        Window w = windows.compute(bucket, (k, old) ->
                old == null || old.minute() != minute ? new Window(minute, new AtomicInteger()) : old);
        int limit = auth ? authPerMinute : apiPerMinute;
        if (w.count().incrementAndGet() > limit) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType("application/problem+json");
            mapper.writeValue(response.getOutputStream(), GlobalExceptionHandler.problem(HttpStatus.TOO_MANY_REQUESTS,
                    ErrorCode.RATE_LIMITED, "Trop de requetes, reessayez dans une minute"));
            return;
        }
        if (windows.size() > 50_000) windows.entrySet().removeIf(e -> e.getValue().minute() != minute);
        chain.doFilter(request, response);
    }
}
