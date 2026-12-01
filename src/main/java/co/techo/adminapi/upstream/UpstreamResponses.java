package co.techo.adminapi.upstream;

import co.techo.commons.error.FieldError;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jboss.logging.Logger;

@ApplicationScoped
public class UpstreamResponses {

    private static final Logger LOG = Logger.getLogger(UpstreamResponses.class);
    private static final Map<Integer, String> RELAYED_CODES = Map.of(
            400, "VALIDATION_ERROR",
            404, "NOT_FOUND",
            409, "CONFLICT",
            422, "RULE_VIOLATION");
    private static final String DEFAULT_DETAIL = "El servicio rechazó la solicitud.";

    private final ObjectMapper mapper;

    UpstreamResponses(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Response relay(Response upstream) {
        try (upstream) {
            byte[] body = bodyOf(upstream);
            if (upstream.getStatusInfo().getFamily() != Response.Status.Family.SUCCESSFUL) {
                throw failure(upstream.getStatus(), body);
            }
            Response.ResponseBuilder relayed = Response.status(upstream.getStatus());
            if (body.length > 0) {
                relayed.entity(body).type(MediaType.APPLICATION_JSON_TYPE);
            }
            return relayed.build();
        }
    }

    public <T> T read(Response upstream, Class<T> type) {
        try (upstream) {
            if (upstream.getStatus() != 200) {
                LOG.warnf("Una dependencia respondió %d a una consulta propia", upstream.getStatus());
                throw UpstreamException.badGateway();
            }
            T value = mapper.readerFor(type)
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(bodyOf(upstream));
            if (value == null) {
                throw UpstreamException.badGateway();
            }
            return value;
        } catch (IOException | IllegalArgumentException unreadable) {
            LOG.warnf("Una dependencia respondió con una forma no esperada: %s", unreadable.getMessage());
            throw UpstreamException.badGateway();
        }
    }

    private static byte[] bodyOf(Response upstream) {
        return upstream.hasEntity() ? upstream.readEntity(byte[].class) : new byte[0];
    }

    private RuntimeException failure(int status, byte[] body) {
        String defaultCode = RELAYED_CODES.get(status);
        if (defaultCode == null) {
            LOG.warnf("Una dependencia respondió %d", status);
            return UpstreamException.badGateway();
        }
        JsonNode problem = parseProblem(body);
        return new UpstreamRejectionException(status,
                text(problem, "code", defaultCode),
                text(problem, "detail", DEFAULT_DETAIL),
                fieldErrors(problem.path("errors")));
    }

    private JsonNode parseProblem(byte[] body) {
        try {
            JsonNode parsed = mapper.readTree(body);
            return parsed == null ? mapper.createObjectNode() : parsed;
        } catch (IOException notJson) {
            return mapper.createObjectNode();
        }
    }

    private static List<FieldError> fieldErrors(JsonNode errors) {
        List<FieldError> result = new ArrayList<>();
        for (JsonNode error : errors) {
            String field = text(error, "field", "");
            String message = text(error, "message", "");
            if (!field.isEmpty() && !message.isEmpty()) {
                result.add(new FieldError(field, message));
            }
        }
        return result;
    }

    private static String text(JsonNode node, String field, String fallback) {
        String value = node.path(field).textValue();
        return value == null || value.isBlank() ? fallback : value;
    }
}
