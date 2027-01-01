import handler.FilmGenreHandler;
import handler.FilmHandler;
import handler.GenreHandler;
import handler.ScreeningHandler;
import http.ApiServer;
import http.JsonRequest;
import http.JsonResponse;
import http.Router;
import infrastructure.JsonConfig;
import infrastructure.MigrationRunner;
import infrastructure.SQLite;
import infrastructure.TransactionManager;
import repository.FilmGenreRepository;
import repository.FilmRepository;
import repository.GenreRepository;
import repository.ScreeningRepository;
import service.FilmGenreService;
import service.FilmService;
import service.GenreService;
import service.ScreeningService;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

public class Main {
    public static void main(String[] args) throws SQLException, IOException {

        // Set database path to the first argument if it exists or to a default value
        Path databasePath = args.length > 0
                ? Path.of(args[0])
                : Path.of("data/marquee.db");

        // Create parent folder if it doesn't exist yet
        Path parent = databasePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        // Connect to the database
        SQLite database = new SQLite(databasePath);
        try (Connection connection = database.getConnection()) {
            // Run migrations
            MigrationRunner.migrate(connection);
        }

        // Transaction manager
        TransactionManager transactionManager = new TransactionManager(database);

        // JSON
        JsonMapper mapper = JsonConfig.create();
        JsonResponse response = new JsonResponse(mapper);
        JsonRequest request = new JsonRequest(mapper);

        // Genres
        GenreRepository genreRepository = new GenreRepository(database);
        GenreService genreService = new GenreService(genreRepository, transactionManager);
        GenreHandler genreHandler = new GenreHandler(genreService, response, request);

        // Film-genre associations
        FilmGenreRepository filmGenreRepository = new FilmGenreRepository(database);
        FilmGenreService filmGenreService = new FilmGenreService(filmGenreRepository);
        FilmGenreHandler filmGenreHandler = new FilmGenreHandler(filmGenreService, response, request);

        // Films
        FilmRepository filmRepository = new FilmRepository(database);
        FilmService filmService = new FilmService(filmRepository, filmGenreRepository, genreRepository, transactionManager);
        FilmHandler filmHandler = new FilmHandler(filmService, response, request);

        // Screenings
        ScreeningRepository screeningRepository = new ScreeningRepository(database);
        ScreeningService screeningService = new ScreeningService(screeningRepository);
        ScreeningHandler screeningHandler = new ScreeningHandler(screeningService, response, request);

        // HTTP
        Router router = new Router(response, genreHandler, filmHandler, filmGenreHandler, screeningHandler);
        ApiServer server = new ApiServer(8080, router);

        // Shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));

        // Start server
        server.start();
    }
}