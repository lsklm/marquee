package service;

import exception.NotFoundException;
import exception.ValidationException;
import model.Genre;
import repository.GenreRepository;

import java.sql.SQLException;
import java.util.List;

public class GenreService {
    private final GenreRepository repository;

    public GenreService(GenreRepository repository) {
        this.repository = repository;
    }

    public List<Genre> findAll() throws SQLException {
        return repository.findAll();
    }

    public Genre create(String name) throws SQLException {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Genre name is required");
        }

        if (name.contains("\u0000")) {
            throw new ValidationException("Genre name must not contain null characters");
        }

        return repository.create(name.strip());
    }

    public void delete(int genreId) throws SQLException {
        if (!repository.delete(genreId)) {
            throw new NotFoundException("Genre not found");
        }
    }
}