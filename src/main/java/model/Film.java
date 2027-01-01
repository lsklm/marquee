package model;

public record Film(
        int filmId,
        String title,
        int year,
        String description,
        String createdAt,
        Integer runtimeMinutes
) {}