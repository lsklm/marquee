package dto;

import model.Screening;

import java.util.List;

public record ScreeningListResponse(
        int page,
        int perPage,
        int total,
        List<Screening> screenings
) {}