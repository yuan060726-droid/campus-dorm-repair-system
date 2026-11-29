package edu.campus.repair.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}
    public record RegisterRequest(
        @NotBlank @Size(min=3, max=50) String username,
        @NotBlank @Pattern(regexp="^(?=.*[A-Za-z])(?=.*\\d).{6,64}$", message="密码至少 6 位且同时包含字母和数字") String password,
        @NotBlank @Size(max=80) String displayName) {}
    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
    public record LoginResponse(String token, String username, String displayName, String role) {}
}
