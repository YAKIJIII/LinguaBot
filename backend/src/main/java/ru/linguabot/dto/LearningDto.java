package ru.linguabot.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public final class LearningDto {
    private LearningDto() {}
    public record CreateProfile(@NotNull @Pattern(regexp = "en|es|de") String language) {}
    public record CreateSession(@Positive Long topicId) {}
    public record SessionCreated(long sessionId) {}
}
