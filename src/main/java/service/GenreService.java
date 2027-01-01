package service;

import exception.NotFoundException;
import exception.ValidationException;
import infrastructure.TransactionManager;
import model.Genre;
import repository.GenreRepository;

import java.sql.SQLException;
import java.util.List;

public class GenreService {
    private final GenreRepository repository;
    private final TransactionManager transactionManager;

    public GenreService(GenreRepository repository, TransactionManager transactionManager) {
        this.repository = repository;
        this.transactionManager = transactionManager;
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
        transactionManager.execute(connection -> {
            if (!repository.delete(connection, genreId)) {
                throw new NotFoundException("Genre not found");
            }

            return null;
        });
    }
}