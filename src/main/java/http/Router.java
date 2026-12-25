package http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import handler.GenreHandler;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

public class Router implements HttpHandler {
    private final JsonResponse response;
    private final GenreHandler genreHandler;

    public Router(JsonResponse response, GenreHandler genreHandler) {
        this.response = response;
        this.genreHandler = genreHandler;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                route(exchange);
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

                    default -> methodNotAllowed(exchange, "GET");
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
}