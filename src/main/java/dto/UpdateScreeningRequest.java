package dto;

public record UpdateScreeningRequest(
        Integer filmId,
        String venue,
        String screeningTime
) {}