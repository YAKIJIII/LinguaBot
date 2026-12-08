package ru.linguabot.dto;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public final class ReviewDto {
    private ReviewDto() {}
    public record Exercise(long id,String type,String prompt,LocalDate dueAt) {}
    public record AttemptRequest(@NotNull UUID attemptId,@NotBlank @Size(max=2000) String answer) {}
    public record AttemptResult(boolean correct,String feedback,LocalDate nextReviewAt) {}
    public record Achievement(String code,String title,Instant earnedAt) {}
    public record Progress(String level,boolean provisional,long learnedWords,long repetitions,List<Achievement> achievements) {}
    public record Notification(long id,long exerciseId,String kind,LocalDate day,Instant readAt) {}
    public record ReadRequest(@NotNull @AssertTrue Boolean read) {}
}
