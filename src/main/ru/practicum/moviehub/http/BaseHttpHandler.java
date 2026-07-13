package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public abstract class BaseHttpHandler implements HttpHandler {
    protected static final String HEADER_JSON = "application/json; charset=UTF-8";

    protected void send204(HttpExchange httpExchange) throws IOException {
        httpExchange.getResponseHeaders().set("Content-Type", HEADER_JSON);
        httpExchange.sendResponseHeaders(204, -1);
    }

    protected void send405(HttpExchange httpExchange) throws IOException {
        httpExchange.sendResponseHeaders(405, -1);
    }

    protected void sendJson(HttpExchange httpExchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        httpExchange.getResponseHeaders().set("Content-Type", HEADER_JSON);
        httpExchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = httpExchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}