package dto;

import java.util.List;

public record FilmListResponse(
        int page,
        int perPage,
        int total,
        List<FilmSummaryResponse> films
) {}