package co.techo.adminapi.contracts;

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

@Path("/leases")
@Produces(MediaType.APPLICATION_JSON)
public class LeasesResource {

    private final ContractsReads reads;
    private final ContractsWrites writes;
    private final UpstreamResponses upstream;

    LeasesResource(@RestClient ContractsReads reads, @RestClient ContractsWrites writes, UpstreamResponses upstream) {
        this.reads = reads;
        this.writes = writes;
        this.upstream = upstream;
    }

    @GET
    public Response list(@BeanParam LeaseFilters filters) {
        return upstream.relay(reads.listLeases(filters));
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response create(byte[] body) {
        return upstream.relay(writes.createLease(JsonBody.required(body)));
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") UUID id) {
        return upstream.relay(reads.getLease(id));
    }

    @POST
    @Path("/{id}/activation")
    public Response activate(@PathParam("id") UUID id) {
        return upstream.relay(writes.activateLease(id));
    }

    @POST
    @Path("/{id}/termination")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response terminate(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.terminateLease(id, JsonBody.required(body)));
    }

    @POST
    @Path("/{id}/rent-increases")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response increaseRent(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.increaseRent(id, JsonBody.required(body)));
    }

    @POST
    @Path("/{id}/documents/upload-url")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response createDocumentUploadUrl(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.createDocumentUploadUrl(id, JsonBody.required(body)));
    }

    @POST
    @Path("/{id}/documents")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response addDocument(@PathParam("id") UUID id, byte[] body) {
        return upstream.relay(writes.addDocument(id, JsonBody.required(body)));
    }

    @GET
    @Path("/{id}/documents/{documentId}/download-url")
    public Response getDocumentDownloadUrl(@PathParam("id") UUID id, @PathParam("documentId") UUID documentId) {
        return upstream.relay(reads.getDocumentDownloadUrl(id, documentId));
    }
}
