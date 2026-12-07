package ru.linguabot.entity;

public record User(long id, String login, String passwordHash) {}
