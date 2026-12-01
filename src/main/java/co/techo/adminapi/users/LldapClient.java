package co.techo.adminapi.users;

import co.techo.adminapi.upstream.ServerErrorMapper;
import co.techo.adminapi.upstream.TraceHeaders;
import co.techo.adminapi.upstream.TransientUpstreamStatusException;
import io.smallrye.faulttolerance.api.ExponentialBackoff;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.annotation.RegisterProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "lldap")
@RegisterClientHeaders(TraceHeaders.class)
@RegisterProvider(ServerErrorMapper.class)
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Timeout(value = 3, unit = ChronoUnit.SECONDS)
@CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, successThreshold = 2)
@Path("/")
public interface LldapClient {

    @POST
    @Path("/auth/simple/login")
    Response login(Credentials credentials);

    @POST
    @Path("/api/graphql")
    @ExponentialBackoff
    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, TimeoutException.class, TransientUpstreamStatusException.class})
    Response query(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, GraphQlQuery query);

    record Credentials(String username, String password) {
    }

    record GraphQlQuery(String query, Map<String, Object> variables) {
    }
}
