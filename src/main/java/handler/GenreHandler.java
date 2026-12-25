package handler;

import com.sun.net.httpserver.HttpExchange;
import dto.CreateGenreRequest;
import exception.ValidationException;
import http.JsonResponse;
import model.Genre;
import service.GenreService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class GenreHandler {
    private final GenreService service;
    private final JsonResponse response;
    private final JsonMapper mapper;

    public GenreHandler(GenreService service, JsonResponse response, JsonMapper mapper) {
        this.service = service;
        this.response = response;
        this.mapper = mapper;
    }

    public void list(HttpExchange exchange) throws SQLException, IOException {
        List<Genre> genres = service.findAll();

        response.send(exchange, 200, genres);
    }

    public void create(HttpExchange exchange) throws SQLException, IOException {
        CreateGenreRequest request;

        try {
            request = mapper.readValue(
                    exchange.getRequestBody(),
                    CreateGenreRequest.class
            );
        } catch (JacksonException e) {
            throw new ValidationException("Invalid JSON request body");
        }

        if (request == null) {
            throw new ValidationException("Request body is required");
        }

        Genre genre = service.create(request.name());

        response.send(exchange, 201, genre);
    }

    public void delete(HttpExchange exchange, int genreId) throws SQLException, IOException {
        service.delete(genreId);
        response.noContent(exchange);
    }
}