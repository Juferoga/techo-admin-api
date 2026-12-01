package co.techo.adminapi.maintenance;

import co.techo.adminapi.upstream.UpstreamResponses;
import co.techo.adminapi.web.JsonBody;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import java.util.UUID;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@Path("/maintenance-requests")
@Produces(MediaType.APPLICATION_JSON)
public class MaintenanceRequestsResource {

    private final MaintenanceReads reads;
    private final MaintenanceWrites writes;
    private final UpstreamResponses upstream;
    private final TechnicianVerifier technicians;

    MaintenanceRequestsResource(@RestClient MaintenanceReads reads, @RestClient MaintenanceWrites writes,
            UpstreamResponses upstream, TechnicianVerifier technicians) {
        this.reads = reads;
        this.writes = writes;
        this.upstream = upstream;
        this.technicians = technicians;
    }

    @GET
    public Response list(@BeanParam RequestFilters filters) {
        return upstream.relay(reads.listRequests(filters));
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") UUID id) {
        return upstream.relay(reads.getRequest(id));
    }

    @POST
    @Path("/{id}/assignment")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response assign(@PathParam("id") UUID id, byte[] body) {
        byte[] assignment = technicians.verifiedAssignment(JsonBody.required(body));
        return upstream.relay(writes.assignRequest(id, assignment));
    }
}
