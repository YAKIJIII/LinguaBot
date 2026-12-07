package ru.linguabot.entity;

import java.time.Instant;

public record DialogueSession(long id, long profileId, Long topicId,
                              Instant startedAt, Instant endedAt) {}
