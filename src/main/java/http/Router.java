package http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import exception.ConflictException;
import exception.NotFoundException;
import exception.ValidationException;
import handler.FilmGenreHandler;
import handler.FilmHandler;
import handler.GenreHandler;
import handler.ScreeningHandler;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Router implements HttpHandler {
    private static final Pattern GENRE_BY_ID = Pattern.compile("/genres/([0-9]+)");
    private static final Pattern FILM_BY_ID = Pattern.compile("/films/([0-9]+)");
    private static final Pattern FILM_GENRES = Pattern.compile("/films/([0-9]+)/genres");
    private static final Pattern FILM_GENRE_BY_ID = Pattern.compile("/films/([0-9]+)/genres/([0-9]+)");
    private static final Pattern SCREENING_BY_ID = Pattern.compile("/screenings/([0-9]+)");
    private final JsonResponse response;
    private final GenreHandler genreHandler;
    private final FilmHandler filmHandler;
    private final FilmGenreHandler filmGenreHandler;
    private final ScreeningHandler screeningHandler;

    public Router(JsonResponse response, GenreHandler genreHandler, FilmHandler filmHandler, FilmGenreHandler filmGenreHandler, ScreeningHandler screeningHandler) {
        this.response = response;
        this.genreHandler = genreHandler;
        this.filmHandler = filmHandler;
        this.filmGenreHandler = filmGenreHandler;
        this.screeningHandler = screeningHandler;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                route(exchange);
            } catch (ValidationException e) {
                response.error(exchange, 400, "Validation failed", List.of(e.getMessage()));
            } catch (ConflictException e) {
                response.error(exchange, 409, e.getMessage());
            } catch (NotFoundException e) {
                response.error(exchange, 404, e.getMessage());
            } catch (Exception e) {
                e.printStackTrace();

                if (exchange.getResponseCode() == -1) {
                    response.error(exchange, 500, "Internal server error");
                }
            }
        }
    }

    private void route(HttpExchange exchange) throws IOException, SQLException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        // Dynamic routes
        Matcher genreMatcher = GENRE_BY_ID.matcher(path);
        Matcher filmMatcher = FILM_BY_ID.matcher(path);
        Matcher filmGenresMatcher = FILM_GENRES.matcher(path);
        Matcher filmGenreMatcher = FILM_GENRE_BY_ID.matcher(path);
        Matcher screeningMatcher = SCREENING_BY_ID.matcher(path);

        if (genreMatcher.matches()) {
            switch (method) {
                case "DELETE" -> genreHandler.delete(exchange, parseId(genreMatcher.group(1)));

                default -> methodNotAllowed(exchange, "DELETE");
            }
            return;
        }

        if (filmMatcher.matches()) {
            switch (method) {
                case "GET" -> filmHandler.getById(exchange, parseId(filmMatcher.group(1)));
                case "PUT" -> filmHandler.update(exchange, parseId(filmMatcher.group(1)));
                case "DELETE" -> filmHandler.delete(exchange, parseId(filmMatcher.group(1)));

                default -> methodNotAllowed(exchange, "GET", "PUT", "DELETE");
            }

            return;
        }

        if (filmGenresMatcher.matches()) {
            switch (method) {
                case "POST" -> filmGenreHandler.assign(exchange, parseId(filmGenresMatcher.group(1)));

                default -> methodNotAllowed(exchange, "POST");
            }

            return;
        }

        if (filmGenreMatcher.matches()) {
            switch (method) {
                case "DELETE" -> filmGenreHandler.remove(exchange, parseId(filmGenreMatcher.group(1)), parseId(filmGenreMatcher.group(2)));

                default -> methodNotAllowed(exchange, "DELETE");
            }

            return;
        }

        if (screeningMatcher.matches()) {
            switch (method) {
                case "GET" -> screeningHandler.getById(exchange, parseId(screeningMatcher.group(1)));
                case "PUT" -> screeningHandler.update(exchange, parseId(screeningMatcher.group(1)));
                case "DELETE" -> screeningHandler.delete(exchange, parseId(screeningMatcher.group(1)));

                default -> methodNotAllowed(exchange, "GET", "PUT", "DELETE");
            }

            return;
        }

        // Static routes
        switch (path) {
            case "/health" -> {
                switch (method) {
                    case "GET" -> response.send(exchange, 200, Map.of("status", "ok"));

                    default -> methodNotAllowed(exchange, "GET");
                }
            }

            case "/genres" -> {
                switch (method) {
                    case "GET" -> genreHandler.list(exchange);
                    case "POST" -> genreHandler.create(exchange);

                    default -> methodNotAllowed(exchange, "GET", "POST");
                }
            }

            case "/films" -> {
                switch (method) {
                    case "GET" -> filmHandler.list(exchange);
                    case "POST" -> filmHandler.create(exchange);

                    default -> methodNotAllowed(exchange, "GET", "POST");
                }
            }

            case "/screenings" -> {
                switch (method) {
                    case "GET" -> screeningHandler.list(exchange);
                    case "POST" -> screeningHandler.create(exchange);

                    default -> methodNotAllowed(exchange, "GET", "POST");
                }
            }

            default -> response.error(exchange, 404,"Route not found");
        }
    }

    private void methodNotAllowed(HttpExchange exchange, String... allowedMethods) throws IOException {
        exchange.getResponseHeaders()
                .set("Allow", String.join(", ", allowedMethods));

        response.error(exchange, 405,"Method not allowed");
    }

    private int parseId(String value) {
        try {
            int id = Integer.parseInt(value);

            if (id <= 0) {
                throw new ValidationException("ID must be a positive integer");
            }

            return id;
        } catch (NumberFormatException e) {
            throw new ValidationException("Invalid ID");
        }
    }
}