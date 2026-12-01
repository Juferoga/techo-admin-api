package co.techo.adminapi.payments;

import co.techo.adminapi.upstream.UpstreamResponses;
import co.techo.adminapi.web.JsonBody;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import java.time.LocalDate;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@Path("/late-fee-rates")
@Produces(MediaType.APPLICATION_JSON)
public class LateFeeRatesResource {

    private final PaymentsReads reads;
    private final PaymentsWrites writes;
    private final UpstreamResponses upstream;

    LateFeeRatesResource(@RestClient PaymentsReads reads, @RestClient PaymentsWrites writes, UpstreamResponses upstream) {
        this.reads = reads;
        this.writes = writes;
        this.upstream = upstream;
    }

    @GET
    public Response list() {
        return upstream.relay(reads.listLateFeeRates());
    }

    @PUT
    @Path("/{validFrom}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response replace(@PathParam("validFrom") LocalDate validFrom, byte[] body) {
        return upstream.relay(writes.replaceLateFeeRate(validFrom, JsonBody.required(body)));
    }
}
