package co.techo.adminapi.web;

import co.techo.adminapi.identity.IdentityProvider;
import co.techo.commons.error.ForbiddenException;
import co.techo.commons.error.UnauthenticatedException;
import co.techo.commons.identity.UserGroups;
import co.techo.commons.identity.UserIdentity;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ResourceInfo;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;

public class AdminAuthorizationFilter {

    private final IdentityProvider identityProvider;
    private final CurrentRequest current;

    AdminAuthorizationFilter(IdentityProvider identityProvider, CurrentRequest current) {
        this.identityProvider = identityProvider;
        this.current = current;
    }

    @ServerRequestFilter(priority = Priorities.AUTHORIZATION)
    void authorize(ContainerRequestContext request, ResourceInfo resource) {
        if (resource.getResourceClass().isAnnotationPresent(PublicEndpoint.class)) {
            return;
        }
        UserIdentity user = identityProvider.identify(request.getHeaders()::get)
                .orElseThrow(() -> new UnauthenticatedException("Inicia sesión para usar la consola."));
        current.authenticate(user);
        if (!user.hasGroup(UserGroups.ADMINS)) {
            throw new ForbiddenException("Solo el grupo de administradores puede usar la consola.");
        }
    }
}
