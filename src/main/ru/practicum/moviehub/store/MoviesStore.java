package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;
import java.util.*;

public class MoviesStore {
    private final Map<Integer, Movie> movies = new HashMap<>();
    private int nextId = 1;

    public List<Movie> getAll() {
        return new ArrayList<>(movies.values());
    }

    public Movie add(String title, int year) {
        int id = nextId++;
        Movie movie = new Movie(id, title, year);
        movies.put(id, movie);
        return movie;
    }

    public Optional<Movie> findById(int id) {
        return Optional.ofNullable(movies.get(id));
    }

    public boolean delete(int id) {
        if (movies.containsKey(id)) {
            movies.remove(id);
            return true;
        } else {
            return false;
        }
    }

    public List<Movie> findByYear(int year) {
        return movies.values().stream()
                .filter(m -> m.getYear() == year)
                .toList();
    }
}