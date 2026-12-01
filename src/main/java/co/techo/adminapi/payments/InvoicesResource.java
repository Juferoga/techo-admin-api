package co.techo.adminapi.payments;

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

@Path("/invoices")
@Produces(MediaType.APPLICATION_JSON)
public class InvoicesResource {

    private final PaymentsReads reads;
    private final PaymentsWrites writes;
    private final UpstreamResponses upstream;

    InvoicesResource(@RestClient PaymentsReads reads, @RestClient PaymentsWrites writes, UpstreamResponses upstream) {
        this.reads = reads;
        this.writes = writes;
        this.upstream = upstream;
    }

    @GET
    public Response list(@BeanParam InvoiceFilters filters) {
        return upstream.relay(reads.listInvoices(filters));
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") UUID id) {
        return upstream.relay(reads.getInvoice(id));
    }

    @POST
    @Path("/generation")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response generate(byte[] body) {
        return upstream.relay(writes.generateInvoices(JsonBody.required(body)));
    }

    @POST
    @Path("/overdue-evaluation")
    public Response evaluateOverdue(byte[] body) {
        return upstream.relay(writes.evaluateOverdue(JsonBody.optional(body)));
    }
}
