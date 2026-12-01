package co.techo.adminapi.web;

import co.techo.adminapi.upstream.TransientUpstreamStatusException;
import co.techo.adminapi.upstream.UpstreamException;
import co.techo.adminapi.upstream.UpstreamStatusException;
import co.techo.commons.error.DomainException;
import co.techo.commons.error.ProblemDetails;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

public class ProblemMappers {

    static final String UNKNOWN_RESOURCE_DETAIL = "No existe el recurso que pides.";

    private static final Logger LOG = Logger.getLogger(ProblemMappers.class);
    private static final Map<Integer, String> FRAMEWORK_CODES = Map.of(
            400, "VALIDATION_ERROR",
            404, "NOT_FOUND",
            405, "METHOD_NOT_ALLOWED",
            406, "NOT_ACCEPTABLE",
            415, "UNSUPPORTED_MEDIA_TYPE");
    private static final Map<Integer, String> FRAMEWORK_DETAILS = Map.of(
            400, "La solicitud tiene datos no válidos.",
            404, UNKNOWN_RESOURCE_DETAIL,
            405, "Este recurso no admite ese método.",
            406, "No es posible responder en el formato que pides.",
            415, "El cuerpo debe ser application/json.");

    private final CurrentRequest current;

    ProblemMappers(CurrentRequest current) {
        this.current = current;
    }

    @ServerExceptionMapper
    Response domain(DomainException failure) {
        return respond(failure.toProblemDetails(current.instance(), current.context().requestId()));
    }

    @ServerExceptionMapper
    Response framework(WebApplicationException failure) {
        int status = failure.getResponse().getStatus();
        if (!FRAMEWORK_CODES.containsKey(status)) {
            return unexpected(failure);
        }
        return respond(problem(status, FRAMEWORK_CODES.get(status), FRAMEWORK_DETAILS.get(status)));
    }

    @ServerExceptionMapper
    Response upstreamStatus(UpstreamStatusException failure) {
        LOG.warnf("Una dependencia respondió %d", failure.status());
        return domain(failure instanceof TransientUpstreamStatusException
                ? UpstreamException.unavailable()
                : UpstreamException.badGateway());
    }

    @ServerExceptionMapper
    Response unreachable(ProcessingException failure) {
        LOG.warn("No se pudo hablar con una dependencia", failure);
        return domain(UpstreamException.unavailable());
    }

    @ServerExceptionMapper
    Response tooSlow(TimeoutException failure) {
        LOG.warnf("Una dependencia tardó demasiado: %s", failure.getMessage());
        return domain(UpstreamException.unavailable());
    }

    @ServerExceptionMapper
    Response circuitOpen(CircuitBreakerOpenException failure) {
        LOG.warnf("El cortacircuitos está abierto: %s", failure.getMessage());
        return domain(UpstreamException.unavailable());
    }

    @ServerExceptionMapper
    Response unexpected(Throwable failure) {
        LOG.error("Fallo inesperado", failure);
        return respond(problem(500, "INTERNAL_ERROR", "Ocurrió un error inesperado."));
    }

    private ProblemDetails problem(int status, String code, String detail) {
        return new ProblemDetails(ProblemDetails.BLANK_TYPE, HttpStatusTitles.of(status), status, detail,
                current.instance(), code, current.context().requestId(), List.of());
    }

    private static Response respond(ProblemDetails problem) {
        return Response.status(problem.status())
                .type(ProblemDetails.MEDIA_TYPE)
                .entity(problem.toMap())
                .build();
    }
}
