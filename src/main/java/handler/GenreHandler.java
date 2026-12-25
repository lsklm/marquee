package handler;

import com.sun.net.httpserver.HttpExchange;
import dto.CreateGenreRequest;
import http.JsonRequest;
import http.JsonResponse;
import model.Genre;
import service.GenreService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class GenreHandler {
    private final GenreService service;
    private final JsonResponse response;
    private final JsonRequest request;

    public GenreHandler(GenreService service, JsonResponse response, JsonRequest request) {
        this.service = service;
        this.response = response;
        this.request = request;
    }

    public void list(HttpExchange exchange) throws SQLException, IOException {
        List<Genre> genres = service.findAll();
        response.send(exchange, 200, genres);
    }

    public void create(HttpExchange exchange) throws SQLException, IOException {
        CreateGenreRequest body = request.read(exchange, CreateGenreRequest.class);
        Genre genre = service.create(body.name());
        response.send(exchange, 201, genre);
    }

    public void delete(HttpExchange exchange, int genreId) throws SQLException, IOException {
        service.delete(genreId);
        response.noContent(exchange);
    }
}