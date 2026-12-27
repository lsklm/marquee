package service;

import exception.NotFoundException;
import exception.ValidationException;
import model.Screening;
import model.ScreeningFilter;
import repository.ScreeningRepository;

import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class ScreeningService {
    private final ScreeningRepository repository;

    public ScreeningService(ScreeningRepository repository) {
        this.repository = repository;
    }

    public int count(ScreeningFilter filter) throws SQLException {
        return repository.count(filter);
    }

    public List<Screening> findAll(ScreeningFilter filter, int page, int perPage) throws SQLException {
        if (page < 1) {
            throw new ValidationException("Page must be a positive integer");
        }

        if (perPage < 1 || perPage > 100) {
            throw new ValidationException("Page size must be between 1 and 100");
        }

        if (filter.filmId() != null) {
            validate(filter.filmId());
        }

        if (filter.date() != null) {
            validateDate(filter.date());
        }

        long offset = (long) (page - 1) * perPage;

        return repository.findAll(filter, perPage, offset);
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

        if (venue.contains("\u0000")) {
            throw new ValidationException("Venue must not contain null characters");
        }
    }

    private void validateDate(String date) {
        try {
            int year = LocalDate.parse(date).getYear();

            if (year < 0 || year > 9999) {
                throw new ValidationException("Date must be between 0000 and 9999");
            }
        } catch (DateTimeParseException e) {
            throw new ValidationException("Date must be a valid YYYY-MM-DD date");
        }
    }

    private String normalizeScreeningTime(String screeningTime) {
        if (screeningTime == null || screeningTime.isBlank()) {
            throw new ValidationException("Screening time is required");
        }

        try {
            Instant instant = Instant.parse(screeningTime).truncatedTo(ChronoUnit.SECONDS);
            int year = instant.atOffset(ZoneOffset.UTC).getYear();

            if (year < 0 || year > 9999) {
                throw new ValidationException("Screening time must be between 0000 and 9999");
            }

            return instant.toString();

        } catch (DateTimeException e) {
            throw new ValidationException("Screening time must be a valid ISO 8601 timestamp");
        }
    }
}