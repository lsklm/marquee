package http;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;

public class ApiServer {
    private final HttpServer server;

    public ApiServer(int port, Router router) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", router);
    }

    public void start() {
        server.start();
        System.out.println("Server listening on: " + server.getAddress().getPort());
    }

    public void stop() {
        server.stop(1);
    }
}