package ru.linguabot.entity;

import java.time.Instant;

public record LearningProfile(long id, long userId, String language, String level,
                              boolean provisional, Instant lastActivityAt) {}
