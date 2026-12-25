package handler;

import com.sun.net.httpserver.HttpExchange;
import http.JsonResponse;
import model.Genre;
import service.GenreService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class GenreHandler {
    private final GenreService service;
    private final JsonResponse response;

    public GenreHandler(GenreService service, JsonResponse response) {
        this.service = service;
        this.response = response;
    }

    public void list(HttpExchange exchange) throws SQLException, IOException {
        List<Genre> genres = service.findAll();

        response.send(exchange, 200, genres);
    }
}