package dto;

import java.util.List;

public record CreateFilmRequest(
        String title,
        Integer year,
        String description,
        Integer runtimeMinutes,
        List<Integer> genreIds
) {}