package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static final int PORT = 8080;
    private MoviesServer server;
    private HttpClient client;
    private final Gson gson = new Gson();

    @BeforeEach
    void setUp() {
        MoviesStore store = new MoviesStore();
        server = new MoviesServer(store, PORT);
        server.start();
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    private void assertContentType(HttpResponse<String> resp) {
        String contentType = resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentType);
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
        assertContentType(resp);
        assertEquals("[]", resp.body().trim());
    }

    @Test
    void getMovies_afterAdding_returnsList() throws Exception {
        String json = "{\"title\":\"Film\",\"year\":2020}";
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        client.send(postReq, HttpResponse.BodyHandlers.discarding());

        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(getReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
        Movie[] movies = gson.fromJson(resp.body(), Movie[].class);
        assertEquals(1, movies.length);
        assertEquals("Film", movies[0].getTitle());
    }

    @Test
    void postMovie_valid_returns201() throws Exception {
        String json = "{\"title\":\"Interstellar\",\"year\":2014}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(201, resp.statusCode());
        assertContentType(resp);
        Movie created = gson.fromJson(resp.body(), Movie.class);
        assertNotNull(created.getId());
        assertEquals("Interstellar", created.getTitle());
        assertEquals(2014, created.getYear());
    }

    @Test
    void postMovie_emptyTitle_returns422() throws Exception {
        String json = "{\"title\":\"\",\"year\":2020}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Ошибка валидации", err.getError());
        assertTrue(err.getDetails().contains("название не должно быть пустым"));
    }

    @Test
    void postMovie_titleTooLong_returns422() throws Exception {
        String longTitle = "a".repeat(101);
        String json = "{\"title\":\"" + longTitle + "\",\"year\":2020}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertTrue(err.getDetails().contains("название не должно превышать 100 символов"));
    }

    @Test
    void postMovie_yearTooLow_returns422() throws Exception {
        String json = "{\"title\":\"Old\",\"year\":1887}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertTrue(err.getDetails().contains("год должен быть не менее 1888"));
    }

    @Test
    void postMovie_yearTooHigh_returns422() throws Exception {
        int currentYear = LocalDate.now().getYear();
        int futureYear = currentYear + 2;
        String json = "{\"title\":\"Future\",\"year\":" + futureYear + "}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertTrue(err.getDetails().contains("год не может быть позже " + (currentYear + 1)));
    }

    @Test
    void postMovie_invalidContentType_returns415() throws Exception {
        String json = "{\"title\":\"Test\",\"year\":2020}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(415, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Неподдерживаемый Content-Type", err.getError());
    }

    @Test
    void postMovie_invalidJson_returns422() throws Exception {
        String invalidJson = "{title:}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(invalidJson, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(422, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Ошибка валидации", err.getError());
        assertTrue(err.getDetails().contains("Некорректный JSON"));
    }

    @Test
    void getMovieById_existing_returns200() throws Exception {
        String json = "{\"title\":\"Test\",\"year\":1999}";
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> postResp = client.send(postReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        Movie created = gson.fromJson(postResp.body(), Movie.class);
        int id = created.getId();

        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + id))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(getReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
        assertContentType(resp);
        Movie found = gson.fromJson(resp.body(), Movie.class);
        assertEquals(created, found);
    }

    @Test
    void getMovieById_notFound_returns404() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/9999"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(404, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Фильм не найден", err.getError());
    }

    @Test
    void getMovieById_invalidId_returns400() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/abc"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Некорректный ID", err.getError());
    }

    @Test
    void deleteMovie_existing_returns204() throws Exception {
        String json = "{\"title\":\"ToDelete\",\"year\":2000}";
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> postResp = client.send(postReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        Movie created = gson.fromJson(postResp.body(), Movie.class);
        int id = created.getId();

        HttpRequest delReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + id))
                .DELETE()
                .build();
        HttpResponse<Void> resp = client.send(delReq, HttpResponse.BodyHandlers.discarding());
        assertEquals(204, resp.statusCode());
    }

    @Test
    void deleteMovie_notFound_returns404() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/9999"))
                .DELETE()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(404, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Фильм не найден", err.getError());
    }

    @Test
    void deleteMovie_invalidId_returns400() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/abc"))
                .DELETE()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Некорректный ID", err.getError());
    }

    @Test
    void getMovies_withYear_returnsFiltered() throws Exception {
        String json1 = "{\"title\":\"Film A\",\"year\":2020}";
        String json2 = "{\"title\":\"Film B\",\"year\":2021}";
        HttpRequest postReq1 = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json1, StandardCharsets.UTF_8))
                .build();
        HttpRequest postReq2 = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json2, StandardCharsets.UTF_8))
                .build();
        client.send(postReq1, HttpResponse.BodyHandlers.discarding());
        client.send(postReq2, HttpResponse.BodyHandlers.discarding());

        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2020"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(getReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
        Movie[] movies = gson.fromJson(resp.body(), Movie[].class);
        assertEquals(1, movies.length);
        assertEquals(2020, movies[0].getYear());
    }

    @Test
    void getMovies_withYear_empty_returnsEmptyArray() throws Exception {
        String json = "{\"title\":\"Film\",\"year\":1990}";
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        client.send(postReq, HttpResponse.BodyHandlers.discarding());

        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2000"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(getReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
        assertEquals("[]", resp.body().trim());
    }

    @Test
    void getMovies_withInvalidYear_returns400() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=abcd"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode());
        ErrorResponse err = gson.fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Некорректный параметр запроса – 'year'", err.getError());
    }

    @Test
    void putMovies_returns405() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .method("PUT", HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(405, resp.statusCode());
    }

    @Test
    void patchMovieId_returns405() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/1"))
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(405, resp.statusCode());
    }
}