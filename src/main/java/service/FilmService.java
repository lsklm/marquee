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
        return repository.findById(filmId).orElseThrow(() -> new NotFoundException("Film not found"));
    }

    public Film create(String title, Integer year, String description) throws SQLException {
        if (title == null || title.isBlank()) {
            throw new ValidationException("Title is required");
        }
        if (year == null || year <= 0) {
            throw new ValidationException("Year must be a positive integer");
        }
        String cleanDescription = description == null ? null : description.strip();
        return repository.create(title.strip(), year, cleanDescription);
    }
}