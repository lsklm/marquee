package service;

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
}