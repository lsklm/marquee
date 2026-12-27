package handler;

import com.sun.net.httpserver.HttpExchange;
import dto.ScreeningListResponse;
import http.JsonRequest;
import http.JsonResponse;
import http.QueryParams;
import model.Screening;
import model.ScreeningFilter;
import service.ScreeningService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class ScreeningHandler {
    private final ScreeningService service;
    private final JsonResponse response;
    private final JsonRequest request;

    public ScreeningHandler(ScreeningService service, JsonResponse response, JsonRequest request) {
        this.service = service;
        this.response = response;
        this.request = request;
    }

    public void list(HttpExchange exchange) throws SQLException, IOException {
        QueryParams params = new QueryParams(exchange);

        int page = params.getInt("page", 1);
        int perPage = params.getInt("per_page", 20);

        ScreeningFilter filter = new ScreeningFilter(
                params.getInt("film_id"),
                params.get("venue"),
                params.get("date")
        );

        List<Screening> screenings = service.findAll(filter, page, perPage);
        int total = service.count(filter);

        ScreeningListResponse result = new ScreeningListResponse(page, perPage, total, screenings);

        response.send(exchange, 200, result);
    }
}