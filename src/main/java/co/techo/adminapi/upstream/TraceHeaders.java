package co.techo.adminapi.upstream;

import co.techo.adminapi.web.CurrentRequest;
import co.techo.commons.http.HeaderNames;
import co.techo.commons.trace.RequestContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import org.eclipse.microprofile.rest.client.ext.ClientHeadersFactory;

@ApplicationScoped
public class TraceHeaders implements ClientHeadersFactory {

    private final CurrentRequest current;

    TraceHeaders(CurrentRequest current) {
        this.current = current;
    }

    @Override
    public MultivaluedMap<String, String> update(
            MultivaluedMap<String, String> incoming, MultivaluedMap<String, String> outgoing) {
        MultivaluedMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putAll(outgoing);
        write(current.context(), headers);
        return headers;
    }

    static void write(RequestContext context, MultivaluedMap<String, String> headers) {
        headers.putSingle(HeaderNames.REQUEST_ID, context.requestId());
        headers.putSingle(HeaderNames.TRACEPARENT, context.traceparent().child().value());
        context.tracestate().ifPresent(state -> headers.putSingle(HeaderNames.TRACESTATE, state));
        context.client().ifPresent(client -> headers.putSingle(HeaderNames.CLIENT, client.value()));
    }
}
