package http;

import com.sun.net.httpserver.HttpExchange;
import exception.ValidationException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public class JsonRequest {
    private final JsonMapper mapper;

    public JsonRequest(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public <T> T read(HttpExchange exchange, Class<T> type) {
        T request;

        try {
            request = mapper.readValue(exchange.getRequestBody(), type);
        } catch (JacksonException e) {
            throw new ValidationException("Invalid JSON request body");
        }

        if (request == null) {
            throw new ValidationException("Request body is required");
        }

        return request;
    }
}