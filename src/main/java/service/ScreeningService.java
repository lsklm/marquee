package service;

import exception.NotFoundException;
import exception.ValidationException;
import model.Screening;
import repository.ScreeningRepository;

import java.sql.SQLException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class ScreeningService {
    private final ScreeningRepository repository;

    public ScreeningService(ScreeningRepository repository) {
        this.repository = repository;
    }

    public List<Screening> findAll() throws SQLException {
        return repository.findAll();
    }

    public Screening findById(int screeningId) throws SQLException {
        return repository.findById(screeningId).orElseThrow(() -> new NotFoundException("Screening not found"));
    }

    public Screening create(Integer filmId, String venue, String screeningTime) throws SQLException {
        validate(filmId);
        validate(venue);
        String normalizedScreeningTime = normalizeScreeningTime(screeningTime);
        return repository.create(filmId, venue.strip(), normalizedScreeningTime);
    }

    public Screening update(int screeningId, Integer filmId, String venue, String screeningTime) throws SQLException {
        validate(filmId);
        validate(venue);
        String normalizedScreeningTime = normalizeScreeningTime(screeningTime);
        return repository.update(screeningId, filmId, venue.strip(), normalizedScreeningTime)
                .orElseThrow(() -> new NotFoundException("Screening not found"));
    }

    public void delete(int screeningId) throws SQLException {
        if (!repository.delete(screeningId)) {
            throw new NotFoundException("Screening not found");
        }
    }

    private void validate(Integer filmId) {
        if (filmId == null || filmId <= 0) {
            throw new ValidationException("Film ID must be a positive integer");
        }
    }

    private void validate(String venue) {
        if (venue == null || venue.isBlank()) {
            throw new ValidationException("Venue is required");
        }
    }

    private String normalizeScreeningTime(String screeningTime) {
        if (screeningTime == null || screeningTime.isBlank()) {
            throw new ValidationException("Screening time is required");
        }

        try {
            return Instant.parse(screeningTime).truncatedTo(ChronoUnit.SECONDS).toString();
        } catch (DateTimeParseException e) {
            throw new ValidationException("Screening time must be a valid ISO 8601 timestamp");
        }
    }
}