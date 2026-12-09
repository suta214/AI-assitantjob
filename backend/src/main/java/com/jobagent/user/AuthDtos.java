package com.jobagent.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 10, max = 128, message = "10 caracteres minimum") String password,
            @NotBlank @Size(max = 200) String fullName) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record ForgotRequest(@NotBlank @Email String email) {}

    public record ResetRequest(@NotBlank String token,
                               @NotBlank @Size(min = 10, max = 128, message = "10 caracteres minimum") String newPassword) {}

    public record UserDto(UUID id, String email, String fullName, Role role, boolean onboardingCompleted,
                          Instant createdAt) {
        public static UserDto of(User u) {
            return new UserDto(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isOnboardingCompleted(),
                    u.getCreatedAt());
        }
    }
}
