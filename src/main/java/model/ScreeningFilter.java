package model;

public record ScreeningFilter(
        Integer filmId,
        String venue,
        String date
) {}