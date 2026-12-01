package co.techo.adminapi.maintenance;

import co.techo.adminapi.upstream.UpstreamException;
import co.techo.adminapi.upstream.UpstreamStatusException;
import co.techo.adminapi.users.DirectoryUser;
import co.techo.adminapi.users.UserDirectory;
import co.techo.commons.error.FieldError;
import co.techo.commons.error.RuleViolationException;
import co.techo.commons.error.ValidationException;
import co.techo.commons.identity.UserGroups;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ProcessingException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.eclipse.microprofile.faulttolerance.exceptions.FaultToleranceException;
import org.jboss.logging.Logger;

@ApplicationScoped
public class TechnicianVerifier {

    public static final String NOT_VALID_CODE = "TECHNICIAN_NOT_VALID";

    private static final Logger LOG = Logger.getLogger(TechnicianVerifier.class);
    private static final String FIELD = "technicianUserId";

    private final UserDirectory directory;
    private final ObjectMapper mapper;

    TechnicianVerifier(UserDirectory directory, ObjectMapper mapper) {
        this.directory = directory;
        this.mapper = mapper;
    }

    public byte[] verifiedAssignment(byte[] body) {
        String userId = requestedTechnician(body);
        boolean technician = technicians().stream().anyMatch(user -> user.userId().equals(userId)
                && user.groups().contains(UserGroups.TECHNICIANS));
        if (!technician) {
            throw new RuleViolationException(
                    NOT_VALID_CODE, "El usuario elegido no existe o no es del grupo de técnicos.");
        }
        return assignmentOf(userId);
    }

    private String requestedTechnician(byte[] body) {
        try {
            String userId = mapper.readTree(body).path(FIELD).textValue();
            if (userId == null || userId.isBlank()) {
                throw new ValidationException(List.of(new FieldError(FIELD, "Indica el usuario del técnico.")));
            }
            return userId;
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private List<DirectoryUser> technicians() {
        try {
            return directory.find(Optional.of(UserGroups.TECHNICIANS));
        } catch (UpstreamException | UpstreamStatusException | ProcessingException
                | FaultToleranceException failure) {
            LOG.warnf("No se pudo comprobar el técnico en el directorio: %s", failure.getMessage());
            throw UpstreamException.unavailable();
        }
    }

    private byte[] assignmentOf(String userId) {
        try {
            return mapper.writeValueAsBytes(Map.of(FIELD, userId));
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
    }
}
