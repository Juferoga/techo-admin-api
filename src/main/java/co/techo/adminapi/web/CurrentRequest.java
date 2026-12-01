package co.techo.adminapi.web;

import co.techo.commons.http.ClientKind;
import co.techo.commons.identity.UserIdentity;
import co.techo.commons.trace.RequestContext;
import jakarta.enterprise.context.RequestScoped;
import java.net.URI;
import java.util.Optional;
import java.util.function.Function;

@RequestScoped
public class CurrentRequest {

    private RequestContext context;
    private UserIdentity user;
    private URI instance;

    public void open(RequestContext receivedContext, URI requestedInstance) {
        this.context = receivedContext;
        this.instance = requestedInstance;
    }

    public RequestContext context() {
        if (context == null) {
            context = contextFrom(header -> null);
        }
        return context;
    }

    public static RequestContext contextFrom(Function<String, String> headerLookup) {
        RequestContext received = RequestContext.from(headerLookup);
        return new RequestContext(
                received.requestId(),
                received.traceparent(),
                received.tracestate(),
                Optional.of(received.client().orElse(ClientKind.ADMIN)));
    }

    public Optional<UserIdentity> user() {
        return Optional.ofNullable(user);
    }

    public UserIdentity requiredUser() {
        return user().orElseThrow(() -> new IllegalStateException("La petición no tiene identidad"));
    }

    public void authenticate(UserIdentity identity) {
        this.user = identity;
    }

    public URI instance() {
        return instance;
    }
}
