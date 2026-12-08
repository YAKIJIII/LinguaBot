package ru.linguabot.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.validation.constraints.*;

public final class AiDto {
    private AiDto() {}
    public record AssessmentRequest(@NotNull @Size(min=3,max=5) List<@NotBlank @Size(max=2000) String> samples) {}
    public record Assessment(String level, boolean provisional, Map<String,Object> features) {}
    public record MessageRequest(@NotNull UUID requestId, @NotBlank @Size(max=2000) String text) {}
    public record Correction(String category, String original, String corrected, String explanation) {}
    public record Turn(String role, String text) {}
    public record Word(long id, String language, String lemma, List<Integer> levelMask) {}
    public record TutorRequest(long sessionId, String language, String level, String topic, List<Turn> history,
                               String text, List<Word> words, List<Correction> commonErrors) {}
    public record TutorReply(String reply, List<Correction> corrections, List<Long> suggestedWordIds) {}
    public record StoredMessage(long id, String role, String text, java.time.Instant createdAt, List<Correction> corrections) {}
    public record History(List<StoredMessage> messages, Long nextCursor) {}
}
