package com.jobagent.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Authentifie la requete a partir du cookie de session JWT. */
public class JwtCookieFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final UserStatusChecker statusChecker;

    public JwtCookieFilter(JwtService jwt, UserStatusChecker statusChecker) {
        this.jwt = jwt;
        this.statusChecker = statusChecker;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (SessionCookies.NAME.equals(c.getName())) {
                    jwt.parseSession(c.getValue())
                            .filter(u -> statusChecker.isActive(u.id()))
                            .ifPresent(u -> {
                                var auth = new UsernamePasswordAuthenticationToken(u, null,
                                        List.of(new SimpleGrantedAuthority("ROLE_" + u.role())));
                                SecurityContextHolder.getContext().setAuthentication(auth);
                            });
                }
            }
        }
        chain.doFilter(request, response);
    }
}
