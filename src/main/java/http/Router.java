package http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Map;

public class Router implements HttpHandler {
    private final JsonMapper mapper;

    public Router(JsonMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            switch (path) {
                case "/health" -> {
                    switch (method) {
                        case "GET" -> sendJson(exchange, 200, Map.of("status", "ok"));

                        default -> methodNotAllowed(exchange, "GET");
                    }
                }

                default -> sendJson(exchange, 404,
                        Map.of("error", Map.of(
                                "code", 404,
                                "message", "Route not found"
                        )));
            }
        }
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] response = mapper.writeValueAsBytes(body);

        exchange.getResponseHeaders()
                .set("Content-type", "application/json");

        exchange.sendResponseHeaders(status, response.length);
        exchange.getResponseBody().write(response);
    }

    private void methodNotAllowed(HttpExchange exchange, String... allowedMethods) throws IOException {
        exchange.getResponseHeaders()
                .set("Allow", String.join(", ", allowedMethods));

        sendJson(exchange, 405,
                Map.of("error", Map.of(
                        "code", 405,
                        "message", "Method not allowed"
                )));
    }
}
