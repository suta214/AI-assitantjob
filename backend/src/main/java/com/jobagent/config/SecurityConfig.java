package com.jobagent.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobagent.common.ErrorCode;
import com.jobagent.common.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwt, UserStatusChecker statusChecker,
                                           AppProperties props, ObjectMapper mapper,
                                           @org.springframework.beans.factory.annotation.Value("${jobagent.security.auth-per-minute:10}") int authPerMinute) throws Exception {
        CookieCsrfTokenRepository csrfRepo = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepo.setCookieCustomizer(c -> c.secure(props.security().secureCookies()).sameSite("Lax").path("/"));

        http
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf
                    .csrfTokenRepository(csrfRepo)
                    .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                    // Authentification JWT sans session : sans cela, le SessionManagementFilter considere chaque
                    // requete authentifiee comme une nouvelle connexion et efface le cookie XSRF-TOKEN.
                    .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy())
                    .ignoringRequestMatchers("/internal/**"))
            .headers(h -> h
                    .contentSecurityPolicy(c -> c.policyDirectives("default-src 'self'; frame-ancestors 'self'; object-src 'none'"))
                    .frameOptions(f -> f.sameOrigin()))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/api/auth/me", "/api/auth/logout").authenticated()
                    .requestMatchers("/api/auth/**").permitAll()
                    .requestMatchers("/actuator/health/**", "/actuator/health").permitAll()
                    .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                    .requestMatchers("/internal/**").hasRole("INTERNAL")
                    .requestMatchers("/api/admin/**").hasRole("ADMIN")
                    .requestMatchers("/api/**").hasAnyRole("CANDIDATE", "ADMIN")
                    .anyRequest().denyAll())
            .exceptionHandling(e -> e
                    .authenticationEntryPoint((req, res, ex) ->
                            writeProblem(mapper, res, HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED, "Authentification requise"))
                    .accessDeniedHandler((req, res, ex) ->
                            writeProblem(mapper, res, HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Acces refuse")))
            .addFilterBefore(new RateLimitFilter(mapper, authPerMinute, 600), UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(new InternalTokenFilter(props.security().internalToken()), UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(new JwtCookieFilter(jwt, statusChecker), UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
            .httpBasic(b -> b.disable())
            .formLogin(f -> f.disable())
            .logout(l -> l.disable());
        return http.build();
    }

    private static void writeProblem(ObjectMapper mapper, HttpServletResponse res, HttpStatus status, ErrorCode code,
                                     String detail) throws java.io.IOException {
        res.setStatus(status.value());
        res.setContentType("application/problem+json");
        mapper.writeValue(res.getOutputStream(), GlobalExceptionHandler.problem(status, code, detail));
    }

    /** Force le chargement du jeton CSRF differe afin que le cookie XSRF-TOKEN soit emis. */
    static final class CsrfCookieFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(jakarta.servlet.http.HttpServletRequest request, HttpServletResponse response,
                                        FilterChain chain) throws jakarta.servlet.ServletException, java.io.IOException {
            CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
            if (token != null) token.getToken();
            chain.doFilter(request, response);
        }
    }
}
