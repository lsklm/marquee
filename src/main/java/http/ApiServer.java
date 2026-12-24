package http;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;

public class ApiServer {
    private final HttpServer server;

    public ApiServer(int port, JsonMapper mapper) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/health", exchange -> {
            byte[] response = mapper.writeValueAsBytes(Map.of("status", "ok"));

            exchange.getResponseHeaders()
                    .set("Content-type", "application/json");

            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
        });
    }

    public void start() {
        server.start();
        System.out.println("Server listening on: " + server.getAddress().getPort());
    }

    public void stop() {
        server.stop(1);
    }
}
