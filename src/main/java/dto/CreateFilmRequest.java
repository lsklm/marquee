package dto;

public record CreateFilmRequest(
        String title,
        Integer year,
        String description,
        Integer runtimeMinutes
) {}