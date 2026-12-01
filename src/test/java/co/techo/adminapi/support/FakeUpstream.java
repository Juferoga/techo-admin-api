package co.techo.adminapi.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public final class FakeUpstream {

    private final HttpServer server;
    private final Map<String, Function<Received, Reply>> routes = new ConcurrentHashMap<>();
    private final List<Received> received = new CopyOnWriteArrayList<>();

    public FakeUpstream() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::handle);
        server.start();
    }

    public URI url() {
        return URI.create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort());
    }

    public void on(String method, String path, Function<Received, Reply> handler) {
        routes.put(method + " " + path, handler);
    }

    public void reply(String method, String path, Reply reply) {
        on(method, path, request -> reply);
    }

    public void replyInOrder(String method, String path, Reply... replies) {
        AtomicInteger next = new AtomicInteger();
        on(method, path, request -> replies[Math.min(next.getAndIncrement(), replies.length - 1)]);
    }

    public List<Received> received() {
        return new ArrayList<>(received);
    }

    public Received onlyRequest() {
        if (received.size() != 1) {
            throw new AssertionError("Se esperaba una sola petición y llegaron " + received);
        }
        return received.getFirst();
    }

    public void reset() {
        routes.clear();
        received.clear();
    }

    public void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.putAll(exchange.getRequestHeaders());
        Received request = new Received(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getRawQuery(),
                headers,
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        received.add(request);
        Reply reply = routes.getOrDefault(request.method() + " " + request.path(), ignored -> Reply.json(404, "{}"))
                .apply(request);
        if (reply.status() == Reply.DROP_CONNECTION) {
            exchange.close();
            return;
        }
        pause(reply.delayMillis());
        byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", reply.contentType());
        exchange.sendResponseHeaders(reply.status(), body.length == 0 ? -1 : body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(body);
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    public record Received(String method, String path, String query, Map<String, List<String>> headers, String body) {

        public String header(String name) {
            List<String> values = headers.get(name);
            return values == null ? null : String.join(",", values);
        }

        public List<String> queryParts() {
            return query == null ? List.of() : List.of(query.split("&"));
        }
    }

    public record Reply(int status, String contentType, String body, long delayMillis) {

        static final int DROP_CONNECTION = -1;

        public static Reply json(int status, String body) {
            return new Reply(status, "application/json", body, 0);
        }

        public static Reply ok(String body) {
            return json(200, body);
        }

        public static Reply empty(int status) {
            return json(status, "");
        }

        public static Reply dropConnection() {
            return json(DROP_CONNECTION, "");
        }

        public Reply delayed(long millis) {
            return new Reply(status, contentType, body, millis);
        }
    }
}
