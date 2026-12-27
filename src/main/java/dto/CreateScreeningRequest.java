package dto;

public record CreateScreeningRequest(
        Integer filmId,
        String venue,
        String screeningTime
) {}