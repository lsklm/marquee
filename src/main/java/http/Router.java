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

            switch (path) {
                case "/health" -> sendJson(exchange, 200, Map.of("status", "ok"));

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
}
