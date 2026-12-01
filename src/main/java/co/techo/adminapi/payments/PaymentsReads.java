package co.techo.adminapi.payments;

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

@RegisterRestClient(configKey = "payments-reads")
@RegisterClientHeaders(ServiceHeaders.class)
@RegisterProvider(ServerErrorMapper.class)
@Produces(MediaType.APPLICATION_JSON)
@Timeout(value = 3, unit = ChronoUnit.SECONDS)
@ExponentialBackoff
@Retry(maxRetries = 2, delay = 200, jitter = 100,
        retryOn = {ProcessingException.class, TimeoutException.class, TransientUpstreamStatusException.class})
@CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000, successThreshold = 2)
@Path("/")
public interface PaymentsReads {

    @GET
    @Path("/invoices")
    Response listInvoices(@BeanParam InvoiceFilters filters);

    @GET
    @Path("/invoices/{id}")
    Response getInvoice(@PathParam("id") UUID id);

    @GET
    @Path("/late-fee-rates")
    Response listLateFeeRates();
}
