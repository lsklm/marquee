package http;

import com.sun.net.httpserver.HttpExchange;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Map;

public class JsonResponse {
    private final JsonMapper mapper;

    public JsonResponse(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public void send(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] response = mapper.writeValueAsBytes(body);

        exchange.getResponseHeaders()
                .set("Content-type", "application/json");

        exchange.sendResponseHeaders(status, response.length);
        exchange.getResponseBody().write(response);
    }

    public void error(HttpExchange exchange, int status, String message) throws IOException {
        send(exchange, status, Map.of(
                "error", Map.of(
                        "code", status,
                        "message", message
                )
        ));
    }

    public void noContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
    }
}
