package service;

import exception.NotFoundException;
import exception.ValidationException;
import repository.FilmGenreRepository;

import java.sql.SQLException;

public class FilmGenreService {
    private final FilmGenreRepository repository;

    public FilmGenreService(FilmGenreRepository repository) {
        this.repository = repository;
    }

    public void assign(int filmId, Integer genreId) throws SQLException {
        if (genreId == null || genreId <= 0) {
            throw new ValidationException("Genre ID must be a positive integer");
        }
        repository.assign(filmId, genreId);
    }

    public void remove(int filmId, int genreId) throws SQLException {
        if (!repository.remove(filmId, genreId)) {
            throw new NotFoundException("Film-genre association not found");
        }
    }
}