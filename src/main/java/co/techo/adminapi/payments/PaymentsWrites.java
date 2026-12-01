package co.techo.adminapi.payments;

import co.techo.adminapi.upstream.ServerErrorMapper;
import co.techo.adminapi.upstream.ServiceHeaders;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.temporal.ChronoUnit;
import java.time.LocalDate;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.annotation.RegisterProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@RegisterRestClient(configKey = "payments-writes")
@RegisterClientHeaders(ServiceHeaders.class)
@RegisterProvider(ServerErrorMapper.class)
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Timeout(value = 15, unit = ChronoUnit.SECONDS)
@CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, successThreshold = 2)
@Path("/")
public interface PaymentsWrites {

    @POST
    @Path("/invoices/generation")
    Response generateInvoices(byte[] body);

    @POST
    @Path("/invoices/overdue-evaluation")
    Response evaluateOverdue(byte[] body);

    @PUT
    @Path("/late-fee-rates/{validFrom}")
    Response replaceLateFeeRate(@PathParam("validFrom") LocalDate validFrom, byte[] body);
}
