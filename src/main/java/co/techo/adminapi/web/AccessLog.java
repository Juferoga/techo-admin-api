package co.techo.adminapi.web;

import co.techo.commons.http.HeaderNames;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.util.Objects;
import java.util.Set;
import org.jboss.logging.Logger;

@ApplicationScoped
public class AccessLog {

    public static final String CATEGORY = "techo.access";
    static final String ROUTE_ATTRIBUTE = "techo.route";
    static final int FILTER_PRIORITY = 1_000;

    private static final Logger LOG = Logger.getLogger(CATEGORY);
    private static final String UNMATCHED_ROUTE = "unmatched";
    private static final Set<String> SILENT_PATHS = Set.of("/health", "/health/", "/metrics", "/metrics/");

    private final ObjectMapper mapper;

    AccessLog(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    void register(@Observes Filters filters) {
        filters.register(this::observe, FILTER_PRIORITY);
    }

    private void observe(RoutingContext routing) {
        if (!SILENT_PATHS.contains(routing.normalizedPath())) {
            long startedAt = System.nanoTime();
            routing.addEndHandler(ended -> LOG.info(line(routing, startedAt)));
        }
        routing.next();
    }

    private String line(RoutingContext routing, long startedAt) {
        Entry entry = new Entry(
                requestIdOf(routing),
                routing.request().method().name(),
                Objects.requireNonNullElse(routing.get(ROUTE_ATTRIBUTE), UNMATCHED_ROUTE),
                routing.response().getStatusCode(),
                (System.nanoTime() - startedAt) / 1_000_000);
        try {
            return mapper.writeValueAsString(entry);
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static String requestIdOf(RoutingContext routing) {
        String answered = routing.response().headers().get(HeaderNames.REQUEST_ID);
        return answered != null
                ? answered
                : CurrentRequest.contextFrom(routing.request()::getHeader).requestId();
    }

    record Entry(String requestId, String method, String route, int status, long durationMs) {
    }
}
