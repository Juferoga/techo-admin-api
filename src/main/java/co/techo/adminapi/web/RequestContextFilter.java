package co.techo.adminapi.web;

import co.techo.commons.http.HeaderNames;
import co.techo.commons.trace.RequestContext;
import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ResourceInfo;
import java.net.URI;
import java.net.URISyntaxException;
import org.jboss.logging.MDC;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

public class RequestContextFilter {

    private static final int MAX_TRACESTATE_LENGTH = 512;

    private final CurrentRequest current;
    private final CurrentVertxRequest vertxRequest;

    RequestContextFilter(CurrentRequest current, CurrentVertxRequest vertxRequest) {
        this.current = current;
        this.vertxRequest = vertxRequest;
    }

    @ServerRequestFilter(preMatching = true, priority = Priorities.AUTHENTICATION - 100)
    void open(ContainerRequestContext request) {
        RequestContext context = CurrentRequest.contextFrom(name -> readHeader(request, name));
        current.open(context, instanceOf(request.getUriInfo().getRequestUri()));
        MDC.put("requestId", context.requestId());
        MDC.put("traceId", context.traceparent().traceId());
    }

    @ServerRequestFilter(priority = Priorities.AUTHENTICATION - 50)
    void rememberRoute(ResourceInfo resource) {
        Path root = resource.getResourceClass().getAnnotation(Path.class);
        Path child = resource.getResourceMethod().getAnnotation(Path.class);
        vertxRequest.getCurrent()
                .put(AccessLog.ROUTE_ATTRIBUTE, root.value() + (child == null ? "" : child.value()));
    }

    @ServerResponseFilter
    void close(ContainerResponseContext response) {
        response.getHeaders().putSingle(HeaderNames.REQUEST_ID, current.context().requestId());
    }

    private static String readHeader(ContainerRequestContext request, String name) {
        String value = request.getHeaderString(name);
        boolean oversizedTracestate =
                HeaderNames.TRACESTATE.equals(name) && value != null && value.length() > MAX_TRACESTATE_LENGTH;
        return oversizedTracestate ? null : value;
    }

    private static URI instanceOf(URI requestUri) {
        try {
            return new URI(null, null, requestUri.getPath(), null);
        } catch (URISyntaxException invalid) {
            return null;
        }
    }
}
