package service;

import exception.NotFoundException;
import exception.ValidationException;
import model.Film;
import model.Genre;
import repository.FilmRepository;
import repository.GenreRepository;

import java.sql.SQLException;
import java.util.List;

public class FilmService {
    private final FilmRepository filmRepository;
    private final GenreRepository genreRepository;

    public FilmService(FilmRepository filmRepository, GenreRepository genreRepository) {
        this.filmRepository = filmRepository;
        this.genreRepository = genreRepository;
    }

    public List<Film> findAll() throws SQLException {
        return filmRepository.findAll();
    }

    public Film findById(int filmId) throws SQLException {
        return filmRepository.findById(filmId)
                .orElseThrow(() -> new NotFoundException("Film not found"));
    }

    public List<Genre> findGenresByFilmId(int filmId) throws SQLException {
        return genreRepository.findByFilmId(filmId);
    }

    public Film create(String title, Integer year, String description) throws SQLException {
        validate(title);
        validate(year);
        return filmRepository.create(title.strip(), year, clean(description));
    }

    public Film update(int filmId, String title, Integer year, String description) throws SQLException {
        validate(title);
        validate(year);
        return filmRepository.update(filmId, title.strip(), year, clean(description))
                .orElseThrow(() -> new NotFoundException("Film not found"));
    }

    public void delete(int filmId) throws SQLException {
        if (!filmRepository.delete(filmId)) {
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