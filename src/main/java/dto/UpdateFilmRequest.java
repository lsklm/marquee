package dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateFilmRequest(
        String title,
        Integer year,
        @JsonProperty(required = true) String description,
        Integer runtimeMinutes
) {}