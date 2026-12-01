package co.techo.adminapi.session;

import co.techo.adminapi.web.CurrentRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/session")
@Produces(MediaType.APPLICATION_JSON)
public class SessionResource {

    private final CurrentRequest current;

    SessionResource(CurrentRequest current) {
        this.current = current;
    }

    @GET
    public Session get() {
        return Session.of(current.requiredUser());
    }
}
