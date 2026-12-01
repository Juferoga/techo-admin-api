package co.techo.adminapi.upstream;

import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.ext.ResponseExceptionMapper;

public class ServerErrorMapper implements ResponseExceptionMapper<UpstreamStatusException> {

    @Override
    public boolean handles(int status, MultivaluedMap<String, Object> headers) {
        return status >= 500;
    }

    @Override
    public UpstreamStatusException toThrowable(Response response) {
        return UpstreamStatusException.of(response.getStatus());
    }
}
