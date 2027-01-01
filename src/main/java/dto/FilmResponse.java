package dto;

import model.Genre;

import java.util.List;

public record FilmResponse(
        int filmId,
        String title,
        int year,
        String description,
        String createdAt,
        Integer runtimeMinutes,
        List<Genre> genres
) {}