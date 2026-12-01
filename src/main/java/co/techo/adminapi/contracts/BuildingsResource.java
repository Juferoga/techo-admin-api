package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.UpstreamResponses;
import co.techo.adminapi.web.JsonBody;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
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

@Path("/buildings")
@Produces(MediaType.APPLICATION_JSON)
public class BuildingsResource {

    private final ContractsReads reads;
    private final ContractsWrites writes;
    private final UpstreamResponses upstream;

    BuildingsResource(@RestClient ContractsReads reads, @RestClient ContractsWrites writes, UpstreamResponses upstream) {
        this.reads = reads;
        this.writes = writes;
        this.upstream = upstream;
    }

    @GET
    public Response list(@BeanParam BuildingFilters filters) {
        return upstream.relay(reads.listBuildings(filters));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response create(byte[] body) {
        return upstream.relay(writes.createBuilding(JsonBody.required(body)));
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") UUID id) {
        return upstream.relay(reads.getBuilding(id));
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response replace(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.replaceBuilding(id, JsonBody.required(body)));
    }
}
