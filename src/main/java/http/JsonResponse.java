package http;

import com.sun.net.httpserver.HttpExchange;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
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
        error(exchange, status, message, List.of());
    }

    public void error(HttpExchange exchange, int status, String message, List<String> details) throws IOException {
        Map<String, Object> error = new HashMap<>();
        error.put("code", status);
        error.put("message", message);

        if (!details.isEmpty()) {
            error.put("details", details);
        }

        send(exchange, status, Map.of("error", error));
    }

    public void noContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
    }
}
