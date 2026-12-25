package service;

import exception.NotFoundException;
import exception.ValidationException;
import model.Film;
import repository.FilmRepository;

import java.sql.SQLException;
import java.util.List;

public class FilmService {
    private final FilmRepository repository;

    public FilmService(FilmRepository repository) {
        this.repository = repository;
    }

    public List<Film> findAll() throws SQLException {
        return repository.findAll();
    }

    public Film findById(int filmId) throws SQLException {
        return repository.findById(filmId)
                .orElseThrow(() -> new NotFoundException("Film not found"));
    }

    public Film create(String title, Integer year, String description) throws SQLException {
        validate(title);
        validate(year);
        return repository.create(title.strip(), year, clean(description));
    }

    public Film update(int filmId, String title, Integer year, String description) throws SQLException {
        validate(title);
        validate(year);
        return repository.update(filmId, title.strip(), year, clean(description))
                .orElseThrow(() -> new NotFoundException("Film not found"));
    }

    public void delete(int filmId) throws SQLException {
        if (!repository.delete(filmId)) {
            throw new NotFoundException("Film not found");
        }
    }

    private void validate(String title) {
        if (title == null || title.isBlank()) {
            throw new ValidationException("Title is required");
        }
    }

    private void validate(Integer year) {
        if (year == null || year <= 0) {
            throw new ValidationException("Year must be a positive integer");
        }
    }

    private String clean(String description) {
        return description == null ? null : description.strip();
    }
}