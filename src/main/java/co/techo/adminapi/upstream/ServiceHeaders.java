package co.techo.adminapi.upstream;

import co.techo.adminapi.identity.HeaderText;
import co.techo.adminapi.web.CurrentRequest;
import co.techo.commons.http.HeaderNames;
import co.techo.commons.identity.UserIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import org.eclipse.microprofile.rest.client.ext.ClientHeadersFactory;

@ApplicationScoped
public class ServiceHeaders implements ClientHeadersFactory {

    private final CurrentRequest current;

    ServiceHeaders(CurrentRequest current) {
        this.current = current;
    }

    @Override
    public MultivaluedMap<String, String> update(
            MultivaluedMap<String, String> incoming, MultivaluedMap<String, String> outgoing) {
        MultivaluedMap<String, String> headers = new MultivaluedHashMap<>();
        headers.putAll(outgoing);
        TraceHeaders.write(current.context(), headers);
        UserIdentity user = current.requiredUser();
        headers.putSingle(HeaderNames.REMOTE_USER, user.userId());
        headers.putSingle(HeaderNames.REMOTE_EMAIL, HeaderText.encode(user.email()));
        headers.putSingle(HeaderNames.REMOTE_NAME, HeaderText.encode(user.name()));
        headers.putSingle(HeaderNames.REMOTE_GROUPS, String.join(",", user.groups().stream().sorted().toList()));
        return headers;
    }
}
