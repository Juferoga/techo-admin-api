package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.UpstreamResponses;
import co.techo.adminapi.web.JsonBody;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@Path("/ipc-rates")
@Produces(MediaType.APPLICATION_JSON)
public class IpcRatesResource {

    private final ContractsReads reads;
    private final ContractsWrites writes;
    private final UpstreamResponses upstream;

    IpcRatesResource(@RestClient ContractsReads reads, @RestClient ContractsWrites writes, UpstreamResponses upstream) {
        this.reads = reads;
        this.writes = writes;
        this.upstream = upstream;
    }

    @GET
    public Response list() {
        return upstream.relay(reads.listIpcRates());
    }

    @PUT
    @Path("/{year}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response replace(@PathParam("year") int year, byte[] body) {
        return upstream.relay(writes.replaceIpcRate(year, JsonBody.required(body)));
    }
}
