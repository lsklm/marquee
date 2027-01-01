package dto;

import model.Genre;

import java.util.List;

public record FilmSummaryResponse(
        int filmId,
        String title,
        int year,
        String createdAt,
        Integer runtimeMinutes,
        List<Genre> genres
) {}