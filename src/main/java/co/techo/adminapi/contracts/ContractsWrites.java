package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.ServerErrorMapper;
import co.techo.adminapi.upstream.ServiceHeaders;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.annotation.RegisterProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "contracts-writes")
@RegisterClientHeaders(ServiceHeaders.class)
@RegisterProvider(ServerErrorMapper.class)
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Timeout(value = 15, unit = ChronoUnit.SECONDS)
@CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, successThreshold = 2)
@Path("/")
public interface ContractsWrites {

    @POST
    @Path("/buildings")
    Response createBuilding(byte[] body);

    @PUT
    @Path("/buildings/{id}")
    Response replaceBuilding(@PathParam("id") UUID id, byte[] body);

    @POST
    @Path("/units")
    Response createUnit(byte[] body);

    @PUT
    @Path("/units/{id}")
    Response replaceUnit(@PathParam("id") UUID id, byte[] body);

    @PUT
    @Path("/units/{id}/status")
    Response replaceUnitStatus(@PathParam("id") UUID id, byte[] body);

    @POST
    @Path("/units/{id}/photos/upload-url")
    Response createPhotoUploadUrl(@PathParam("id") UUID id, byte[] body);

    @POST
    @Path("/units/{id}/photos")
    Response addPhoto(@PathParam("id") UUID id, byte[] body);

    @DELETE
    @Path("/units/{id}/photos/{photoId}")
    Response deletePhoto(@PathParam("id") UUID id, @PathParam("photoId") UUID photoId);

    @POST
    @Path("/leases")
    Response createLease(byte[] body);

    @POST
    @Path("/leases/{id}/activation")
    Response activateLease(@PathParam("id") UUID id);

    @POST
    @Path("/leases/{id}/termination")
    Response terminateLease(@PathParam("id") UUID id, byte[] body);

    @POST
    @Path("/leases/{id}/rent-increases")
    Response increaseRent(@PathParam("id") UUID id, byte[] body);

    @POST
    @Path("/leases/{id}/documents/upload-url")
    Response createDocumentUploadUrl(@PathParam("id") UUID id, byte[] body);

    @POST
    @Path("/leases/{id}/documents")
    Response addDocument(@PathParam("id") UUID id, byte[] body);

    @PUT
    @Path("/ipc-rates/{year}")
    Response replaceIpcRate(@PathParam("year") int year, byte[] body);
}
