package service;

import exception.NotFoundException;
import exception.ValidationException;
import infrastructure.TransactionManager;
import model.Film;
import model.FilmFilter;
import model.Genre;
import repository.FilmGenreRepository;
import repository.FilmRepository;
import repository.GenreRepository;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public class FilmService {
    private final FilmRepository filmRepository;
    private final FilmGenreRepository filmGenreRepository;
    private final GenreRepository genreRepository;
    private final TransactionManager transactionManager;

    public FilmService(FilmRepository filmRepository,
                       FilmGenreRepository filmGenreRepository,
                       GenreRepository genreRepository,
                       TransactionManager transactionManager) {
        this.filmRepository = filmRepository;
        this.filmGenreRepository = filmGenreRepository;
        this.genreRepository = genreRepository;
        this.transactionManager = transactionManager;
    }

    public int count(FilmFilter filter) throws SQLException {
        return filmRepository.count(filter);
    }

    public List<Film> findAll(FilmFilter filter, int page, int perPage) throws SQLException {
        if (page < 1) {
            throw new ValidationException("Page must be a positive integer");
        }

        if (perPage < 1 || perPage > 100) {
            throw new ValidationException("Page size must be between 1 and 100");
        }

        long offset = (long) (page - 1) * perPage;

        if (filter.year() != null) {
            validate(filter.year());
        }

        return filmRepository.findAll(filter, perPage, offset);
    }

    public Film findById(int filmId) throws SQLException {
        return filmRepository.findById(filmId)
                .orElseThrow(() -> new NotFoundException("Film not found"));
    }

    public List<Genre> findGenresByFilmId(int filmId) throws SQLException {
        return genreRepository.findByFilmId(filmId);
    }

    public Map<Integer, List<Genre>> findGenresByFilmIds(List<Integer> filmIds) throws SQLException {
        return genreRepository.findByFilmIds(filmIds);
    }

    public Film create(String title, Integer year, String description, Integer runtimeMinutes, List<Integer> genreIds) throws SQLException {
        validate(title);
        validate(year);
        validateRuntime(runtimeMinutes);

        String cleanedDescription = clean(description);
        List<Integer> ids = genreIds == null ? List.of() : genreIds;

        for (Integer genreId : ids) {
            if (genreId == null || genreId <= 0) {
                throw new ValidationException("Genre ID must be a positive integer");
            }
        }

        return transactionManager.execute(connection -> {
            Film film = filmRepository.create(connection, title.strip(), year, cleanedDescription, runtimeMinutes);

            for (Integer genreId : ids) {
                filmGenreRepository.assign(connection, film.filmId(), genreId);
            }

            return film;
        });
    }

    public Film update(int filmId, String title, Integer year, String description, Integer runtimeMinutes) throws SQLException {
        validate(title);
        validate(year);
        validateRuntime(runtimeMinutes);
        return filmRepository.update(filmId, title.strip(), year, clean(description), runtimeMinutes)
                .orElseThrow(() -> new NotFoundException("Film not found"));
    }

    public void delete(int filmId) throws SQLException {
        transactionManager.execute(connection -> {
            if (!filmRepository.delete(connection, filmId)) {
                throw new NotFoundException("Film not found");
            }

            return null;
        });
    }

    private void validate(String title) {
        if (title == null || title.isBlank()) {
            throw new ValidationException("Title is required");
        }

        if (title.contains("\u0000")) {
            throw new ValidationException("Title must not contain null characters");
        }
    }

    private void validate(Integer year) {
        if (year == null || year <= 0) {
            throw new ValidationException("Year must be a positive integer");
        }
    }

    private void validateRuntime(Integer runtimeMinutes) {
        if (runtimeMinutes != null && runtimeMinutes <= 0) {
            throw new ValidationException("Runtime must be a positive integer or null");
        }
    }

    private String clean(String description) {
        if (description != null && description.contains("\u0000")) {
            throw new ValidationException("Description must not contain null characters");
        }

        return description == null ? null : description.strip();
    }
}