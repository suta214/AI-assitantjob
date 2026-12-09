package com.jobagent.user;

import com.jobagent.config.CurrentUser;
import com.jobagent.config.JwtService;
import com.jobagent.config.SessionCookies;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final JwtService jwt;
    private final SessionCookies cookies;

    public AuthController(AuthService auth, JwtService jwt, SessionCookies cookies) {
        this.auth = auth;
        this.jwt = jwt;
        this.cookies = cookies;
    }

    /** Pose le cookie XSRF-TOKEN (via le filtre CSRF). */
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.UserDto register(@Valid @RequestBody AuthDtos.RegisterRequest req, HttpServletResponse res) {
        User u = auth.register(req);
        startSession(u, res);
        return AuthDtos.UserDto.of(u);
    }

    @PostMapping("/login")
    public AuthDtos.UserDto login(@Valid @RequestBody AuthDtos.LoginRequest req, HttpServletResponse res) {
        User u = auth.login(req);
        startSession(u, res);
        return AuthDtos.UserDto.of(u);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse res) {
        cookies.clear(res);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public AuthDtos.UserDto me() {
        return AuthDtos.UserDto.of(auth.get(CurrentUser.id()));
    }

    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgot(@Valid @RequestBody AuthDtos.ForgotRequest req) {
        auth.forgotPassword(req.email());
    }

    @PostMapping("/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody AuthDtos.ResetRequest req) {
        auth.resetPassword(req);
    }

    private void startSession(User u, HttpServletResponse res) {
        cookies.write(res, jwt.issueSession(u.getId(), u.getEmail(), u.getRole().name()), jwt.sessionDuration());
    }
}
