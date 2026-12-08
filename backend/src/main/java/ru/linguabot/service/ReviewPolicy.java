package ru.linguabot.service;

import java.time.LocalDate;
import java.util.Locale;
import java.text.Normalizer;

public final class ReviewPolicy {
    private static final int[] INTERVALS = {1, 3, 7, 14, 30};
    private ReviewPolicy() {}
    public record Result(int repeated, int errors, int streak, LocalDate nextReviewAt) {}
    public static Result advance(int repeated, int errors, int streak, boolean correct, LocalDate today) {
        if (repeated < 0 || errors < 0 || errors > repeated || streak < 0 || streak > repeated-errors)
            throw new IllegalArgumentException("Invalid review counters");
        int next = correct ? streak+1 : 0;
        int days = correct ? INTERVALS[Math.min(next-1, INTERVALS.length-1)] : 1;
        return new Result(repeated+1, errors+(correct?0:1), next, today.plusDays(days));
    }
    public static String normalize(String value) {
        return Normalizer.normalize(value.strip(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }
}
