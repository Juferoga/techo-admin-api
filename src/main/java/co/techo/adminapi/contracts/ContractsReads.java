package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.ServerErrorMapper;
import co.techo.adminapi.upstream.ServiceHeaders;
import co.techo.adminapi.upstream.TransientUpstreamStatusException;
import io.smallrye.faulttolerance.api.ExponentialBackoff;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.annotation.RegisterProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "contracts-reads")
@RegisterClientHeaders(ServiceHeaders.class)
@RegisterProvider(ServerErrorMapper.class)
@Produces(MediaType.APPLICATION_JSON)
@Timeout(value = 3, unit = ChronoUnit.SECONDS)
@ExponentialBackoff
@Retry(maxRetries = 2, delay = 200, jitter = 100,
        retryOn = {ProcessingException.class, TimeoutException.class, TransientUpstreamStatusException.class})
@CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, successThreshold = 2)
@Path("/")
public interface ContractsReads {

    @GET
    @Path("/buildings")
    Response listBuildings(@BeanParam BuildingFilters filters);

    @GET
    @Path("/buildings/{id}")
    Response getBuilding(@PathParam("id") UUID id);

    @GET
    @Path("/units")
    Response listUnits(@BeanParam UnitFilters filters);

    @GET
    @Path("/units/{id}")
    Response getUnit(@PathParam("id") UUID id);

    @GET
    @Path("/leases")
    Response listLeases(@BeanParam LeaseFilters filters);

    @GET
    @Path("/leases/{id}")
    Response getLease(@PathParam("id") UUID id);

    @GET
    @Path("/leases/{id}/documents/{documentId}/download-url")
    Response getDocumentDownloadUrl(@PathParam("id") UUID id, @PathParam("documentId") UUID documentId);

    @GET
    @Path("/ipc-rates")
    Response listIpcRates();
}
