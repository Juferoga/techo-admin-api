package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.UpstreamResponses;
import co.techo.adminapi.web.JsonBody;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import java.util.UUID;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@Path("/units")
@Produces(MediaType.APPLICATION_JSON)
public class UnitsResource {

    private final ContractsReads reads;
    private final ContractsWrites writes;
    private final UpstreamResponses upstream;

    UnitsResource(@RestClient ContractsReads reads, @RestClient ContractsWrites writes, UpstreamResponses upstream) {
        this.reads = reads;
        this.writes = writes;
        this.upstream = upstream;
    }

    @GET
    public Response list(@BeanParam UnitFilters filters) {
        return upstream.relay(reads.listUnits(filters));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response create(byte[] body) {
        return upstream.relay(writes.createUnit(JsonBody.required(body)));
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") UUID id) {
        return upstream.relay(reads.getUnit(id));
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response replace(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.replaceUnit(id, JsonBody.required(body)));
    }

    @PUT
    @Path("/{id}/status")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response replaceStatus(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.replaceUnitStatus(id, JsonBody.required(body)));
    }

    @POST
    @Path("/{id}/photos/upload-url")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response createPhotoUploadUrl(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.createPhotoUploadUrl(id, JsonBody.required(body)));
    }

    @POST
    @Path("/{id}/photos")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response addPhoto(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.addPhoto(id, JsonBody.required(body)));
    }

    @DELETE
    @Path("/{id}/photos/{photoId}")
    public Response deletePhoto(@PathParam("id") UUID id, @PathParam("photoId") UUID photoId) {
        return upstream.relay(writes.deletePhoto(id, photoId));
    }
}
