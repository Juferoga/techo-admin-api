package co.techo.adminapi.web;

import co.techo.commons.error.NotFoundException;
import co.techo.commons.error.ProblemDetails;
import co.techo.commons.http.HeaderNames;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.net.URI;
import java.net.URISyntaxException;

@ApplicationScoped
public class MetricsSubpaths {

    private static final String PREFIX = "/metrics/";

    private final ObjectMapper mapper;

    MetricsSubpaths(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    void register(@Observes Filters filters) {
        filters.register(this::reject, AccessLog.FILTER_PRIORITY - 1);
    }

    private void reject(RoutingContext routing) {
        String path = routing.normalizedPath();
        if (!path.startsWith(PREFIX) || path.length() == PREFIX.length()) {
            routing.next();
            return;
        }
        String requestId = CurrentRequest.contextFrom(routing.request()::getHeader).requestId();
        ProblemDetails problem = new NotFoundException(ProblemMappers.UNKNOWN_RESOURCE_DETAIL)
                .toProblemDetails(instanceOf(path), requestId);
        try {
            routing.response()
                    .setStatusCode(problem.status())
                    .putHeader(HeaderNames.REQUEST_ID, requestId)
                    .putHeader("Content-Type", ProblemDetails.MEDIA_TYPE)
                    .end(mapper.writeValueAsString(problem.toMap()));
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static URI instanceOf(String path) {
        try {
            return new URI(null, null, path, null);
        } catch (URISyntaxException invalid) {
            return null;
        }
    }
}
