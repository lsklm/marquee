package http;

import com.sun.net.httpserver.HttpExchange;
import exception.ValidationException;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class QueryParams {
    private final Map<String, String> params = new HashMap<>();

    public QueryParams(HttpExchange exchange) {
        String query = exchange.getRequestURI().getRawQuery();

        if (query == null || query.isBlank()) {
            return;
        }

        for (String pair : query.split("&")) {
            String[] parts = pair.split("=", 2);

            String key = decode(parts[0]);
            String value = parts.length > 1 ? decode(parts[1]) : "";

            params.put(key, value);
        }
    }

    private String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid query parameter encoding");
        }
    }

    public String get(String key) {
        return params.get(key);
    }

    public Integer getInt(String key) {
        String value = params.get(key);

        if (value == null) {
            return null;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ValidationException(key + " must be an integer");
        }
    }

    public int getInt(String key, int defaultValue) {
        Integer value = getInt(key);

        return value == null ? defaultValue : value;
    }
}