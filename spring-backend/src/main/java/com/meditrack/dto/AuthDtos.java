package com.meditrack.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 2, max = 255) String fullName,
            @NotBlank @Size(min = 8) String password,
            @Pattern(regexp = "^(admin|doctor|patient)$") String role) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    /** Serialized as access_token, token_type, user_id, role, full_name (global SNAKE_CASE). */
    public record TokenResponse(String accessToken, String tokenType, Integer userId, String role, String fullName) {
        public static TokenResponse of(String token, Integer userId, String role, String fullName) {
            return new TokenResponse(token, "bearer", userId, role, fullName);
        }
    }
}
