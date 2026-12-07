package ru.linguabot.error;

public record ApiError(String code, String message, boolean retryable) {}
