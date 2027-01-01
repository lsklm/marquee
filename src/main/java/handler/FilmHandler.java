package handler;

import com.sun.net.httpserver.HttpExchange;
import dto.*;
import http.JsonRequest;
import http.JsonResponse;
import http.QueryParams;
import model.Film;
import model.FilmFilter;
import model.Genre;
import service.FilmService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
        QueryParams params = new QueryParams(exchange);

        int page = params.getInt("page", 1);
        int perPage = params.getInt("per_page", 20);

        FilmFilter filter = new FilmFilter(
                params.get("title"),
                params.getInt("year"),
                params.get("genre")
        );

        List<Film> films = service.findAll(filter, page, perPage);
        int total = service.count(filter);

        List<Integer> filmIds = films.stream()
                .map(Film::filmId)
                .toList();
        Map<Integer, List<Genre>> genresByFilmId = service.findGenresByFilmIds(filmIds);
        List<FilmSummaryResponse> summaries = new ArrayList<>();

        for (Film film : films) {
            summaries.add(new FilmSummaryResponse(
                    film.filmId(),
                    film.title(),
                    film.year(),
                    film.createdAt(),
                    film.runtimeMinutes(),
                    genresByFilmId.getOrDefault(film.filmId(), List.of())
            ));
        }
        
        FilmListResponse result = new FilmListResponse(
                page,
                perPage,
                total,
                summaries
        );

        response.send(exchange, 200, result);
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
                body.description(),
                body.runtimeMinutes(),
                body.genreIds()
        );

        response.send(exchange, 201, toResponse(film));
    }

    public void update(HttpExchange exchange, int filmId) throws SQLException, IOException {
        UpdateFilmRequest body = request.read(exchange, UpdateFilmRequest.class);

        Film film = service.update(
                filmId,
                body.title(),
                body.year(),
                body.description(),
                body.runtimeMinutes()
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
                film.runtimeMinutes(),
                service.findGenresByFilmId(film.filmId())
        );
    }
}