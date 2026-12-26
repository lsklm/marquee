package handler;

import com.sun.net.httpserver.HttpExchange;
import dto.AssignGenreRequest;
import http.JsonRequest;
import http.JsonResponse;
import service.FilmGenreService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

public class FilmGenreHandler {
    private final FilmGenreService service;
    private final JsonResponse response;
    private final JsonRequest request;

    public FilmGenreHandler(FilmGenreService service, JsonResponse response, JsonRequest request) {
        this.service = service;
        this.response = response;
        this.request = request;
    }

    public void assign(HttpExchange exchange, int filmId) throws SQLException, IOException {
        AssignGenreRequest body = request.read(exchange, AssignGenreRequest.class);

        service.assign(filmId, body.genreId());
        response.send(exchange, 201, Map.of(
                "film_id", filmId,
                "genre_id", body.genreId()
        ));
    }

    public void remove(HttpExchange exchange, int filmId, int genreId) throws IOException, SQLException {
        service.remove(filmId, genreId);
        response.noContent(exchange);
    }
}