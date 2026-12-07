package ru.linguabot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDto {
    private AuthDto() {}

    public record Credentials(
        @NotNull @Pattern(regexp = "[A-Za-z0-9_.-]{3,64}") String login,
        @NotNull @Size(min = 8, max = 72) String password) {}
    public record Registered(long userId) {}
    public record Token(String accessToken, String tokenType, long expiresIn) {}
}
