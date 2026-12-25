package handler;

import com.sun.net.httpserver.HttpExchange;
import dto.CreateFilmRequest;
import dto.FilmResponse;
import dto.UpdateFilmRequest;
import http.JsonRequest;
import http.JsonResponse;
import model.Film;
import service.FilmService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class FilmHandler {
    private final FilmService service;
    private final JsonResponse response;
    private final JsonRequest request;

    public FilmHandler(FilmService service, JsonResponse response, JsonRequest request) {
        this.service = service;
        this.response = response;
        this.request = request;
    }

    public void list(HttpExchange exchange) throws SQLException, IOException {
        List<Film> films = service.findAll();

        response.send(exchange, 200, films);
    }

    public void getById(HttpExchange exchange, int filmId) throws SQLException, IOException {
        Film film = service.findById(filmId);

        response.send(exchange, 200, toResponse(film));
    }

    public void create(HttpExchange exchange) throws SQLException, IOException {
        CreateFilmRequest body = request.read(exchange, CreateFilmRequest.class);

        Film film = service.create(
                body.title(),
                body.year(),
                body.description()
        );

        response.send(exchange, 201, toResponse(film));
    }

    public void update(HttpExchange exchange, int filmId) throws SQLException, IOException {
        UpdateFilmRequest body = request.read(exchange, UpdateFilmRequest.class);

        Film film = service.update(
                filmId,
                body.title(),
                body.year(),
                body.description()
        );

        response.send(exchange, 200, toResponse(film));
    }

    public void delete(HttpExchange exchange, int filmId) throws SQLException, IOException {
        service.delete(filmId);
        response.noContent(exchange);
    }

    private FilmResponse toResponse(Film film) throws SQLException {
        return new FilmResponse(
                film.filmId(),
                film.title(),
                film.year(),
                film.description(),
                film.createdAt(),
                service.findGenresByFilmId(film.filmId())
        );
    }
}