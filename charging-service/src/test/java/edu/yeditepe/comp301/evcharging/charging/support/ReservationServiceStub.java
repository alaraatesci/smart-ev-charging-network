package edu.yeditepe.comp301.evcharging.charging.support;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Local HTTP stub for Reservation Service (GET /api/reservations/{id}), used only by tests.
 * It is a real HTTP server, so connection handling, timeouts and retries are exercised for real.
 */
public final class ReservationServiceStub {

    private static final ReservationServiceStub INSTANCE = new ReservationServiceStub();
    private static final String PATH_PREFIX = "/api/reservations/";

    private final HttpServer server;
    private final Map<Long, StubResponse> responses = new ConcurrentHashMap<>();
    private final Map<Long, AtomicInteger> hits = new ConcurrentHashMap<>();
    private final List<String> authorizationHeaders = new CopyOnWriteArrayList<>();

    private record StubResponse(int status, String body, long delayMillis) {
    }

    private ReservationServiceStub() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        }
        catch (IOException ex) {
            throw new IllegalStateException("Could not start reservation stub", ex);
        }
        server.setExecutor(Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "reservation-stub");
            thread.setDaemon(true);
            return thread;
        }));
        server.createContext(PATH_PREFIX, this::handle);
        server.start();
    }

    public static ReservationServiceStub instance() {
        return INSTANCE;
    }

    public String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void reset() {
        responses.clear();
        hits.clear();
        authorizationHeaders.clear();
    }

    public void willReturnReservation(long id, String userId, String status, Instant startTime, Instant endTime,
                                      String pricePerKwh, String currency) {
        willReturnReservation(id, userId, status, startTime, endTime, pricePerKwh, currency, 0);
    }

    public void willReturnReservation(long id, String userId, String status, Instant startTime, Instant endTime,
                                      String pricePerKwh, String currency, long delayMillis) {
        String body = """
                {"id":%d,"userId":"%s","chargingPointId":7,"status":"%s","startTime":"%s","endTime":"%s",\
                "pricePerKwh":%s,"currency":%s}"""
                .formatted(id, userId, status, startTime, endTime, pricePerKwh == null ? "null" : pricePerKwh,
                        currency == null ? "null" : "\"" + currency + "\"");
        responses.put(id, new StubResponse(200, body, delayMillis));
    }

    public void willReturn(long id, int status, String body, long delayMillis) {
        responses.put(id, new StubResponse(status, body, delayMillis));
    }

    public int hits(long id) {
        AtomicInteger counter = hits.get(id);
        return counter == null ? 0 : counter.get();
    }

    public String lastAuthorizationHeader() {
        return authorizationHeaders.isEmpty() ? null : authorizationHeaders.getLast();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            long id = Long.parseLong(exchange.getRequestURI().getPath().substring(PATH_PREFIX.length()));
            hits.computeIfAbsent(id, key -> new AtomicInteger()).incrementAndGet();
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            if (authorization != null) {
                authorizationHeaders.add(authorization);
            }
            StubResponse response = responses.getOrDefault(id,
                    new StubResponse(404, "{\"title\":\"Not Found\",\"status\":404}", 0));
            if (response.delayMillis() > 0) {
                Thread.sleep(response.delayMillis());
            }
            byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(response.status(), bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        catch (IOException ex) {
            // The client gave up (timeout test); nothing to do.
        }
    }
}
