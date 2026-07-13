package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;
import ru.practicum.moviehub.store.RequestDTO;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;
    private final Gson gson = new Gson();
    private static final String YEAR_PARAM = "year=";

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange httpExchange) throws IOException {
        String method = httpExchange.getRequestMethod();
        String path = httpExchange.getRequestURI().getPath();
        String query = httpExchange.getRequestURI().getQuery();

        try {
            switch (method) {
                case "GET":
                    handleGet(httpExchange, path, query);
                    break;
                case "POST":
                    handlePost(httpExchange);
                    break;
                case "DELETE":
                    handleDelete(httpExchange, path);
                    break;
                default:
                    send405(httpExchange);
            }
        } catch (NumberFormatException e) {
            sendJson(httpExchange, 400, gson.toJson(new ErrorResponse("Некорректный ID", List.of())));
        } catch (IllegalArgumentException e) {
            sendJson(httpExchange, 400, gson.toJson(new ErrorResponse(e.getMessage(), List.of())));
        } finally {
            httpExchange.close();
        }
    }

    private void handleGet(HttpExchange httpExchange, String path, String query) throws IOException {
        if (path.equals("/movies") && query != null && query.startsWith(YEAR_PARAM)) {
            String yearString = query.substring(YEAR_PARAM.length());
            try {
                int year = Integer.parseInt(yearString);
                List<Movie> filtered = store.findByYear(year);
                sendJson(httpExchange, 200, gson.toJson(filtered));
            } catch (NumberFormatException e) {
                sendJson(httpExchange, 400, gson.toJson(new ErrorResponse("Некорректный параметр запроса – 'year'", List.of())));
            }
            return;
        }

        if (path.equals("/movies")) {
            List<Movie> all = store.getAll();
            sendJson(httpExchange, 200, gson.toJson(all));
            return;
        }

        String[] segments = path.split("/");
        if (segments.length == 3 && segments[1].equals("movies")) {
            int id = Integer.parseInt(segments[2]);
            Optional<Movie> movie = store.findById(id);
            if (movie.isPresent()) {
                sendJson(httpExchange, 200, gson.toJson(movie.get()));
            } else {
                sendJson(httpExchange, 404, gson.toJson(new ErrorResponse("Фильм не найден", List.of())));
            }
            return;
        }

        send405(httpExchange);
    }

    private void handlePost(HttpExchange httpExchange) throws IOException {
        // Проверка Content-Type
        String contentType = httpExchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.startsWith("application/json")) {
            sendJson(httpExchange, 415, gson.toJson(new ErrorResponse("Неподдерживаемый Content-Type", List.of())));
            return;
        }

        InputStream is = httpExchange.getRequestBody();
        byte[] bodyBytes = is.readAllBytes();
        String body = new String(bodyBytes, StandardCharsets.UTF_8);

        RequestDTO request;
        try {
            request = gson.fromJson(body, RequestDTO.class);
        } catch (JsonSyntaxException e) {
            sendJson(httpExchange, 422, gson.toJson(new ErrorResponse("Ошибка валидации", List.of("Некорректный JSON"))));
            return;
        }

        String title = request.getTitle();
        int year = request.getYear();

        List<String> errors = validate(request);
        if (!errors.isEmpty()) {
            sendJson(httpExchange, 422, gson.toJson(new ErrorResponse("Ошибка валидации", errors)));
            return;
        }

        Movie added = store.add(title, year);
        sendJson(httpExchange, 201, gson.toJson(added));
    }

    private void handleDelete(HttpExchange httpExchange, String path) throws IOException {
        String[] segments = path.split("/");
        if (segments.length == 3 && segments[1].equals("movies")) {
            int id = Integer.parseInt(segments[2]);
            if (store.delete(id)) {
                send204(httpExchange);
            } else {
                sendJson(httpExchange, 404, gson.toJson(new ErrorResponse("Фильм не найден", List.of())));
            }
        } else {
            send405(httpExchange);
        }
    }

    private List<String> validate(RequestDTO request) {
        List<String> errors = new ArrayList<>();
        int currentYear = LocalDate.now().getYear();

        String title = request.getTitle();
        int year = request.getYear();

        if (title == null || title.isBlank()) {
            errors.add("название не должно быть пустым");
        } else if (title.length() > 100) {
            errors.add("название не должно превышать 100 символов");
        }

        if (year < 1888) {
            errors.add("год должен быть не менее 1888");
        }
        if (year > currentYear + 1) {
            errors.add("год не может быть позже " + (currentYear + 1));
        }

        return errors;
    }
}