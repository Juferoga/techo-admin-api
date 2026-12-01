package co.techo.adminapi.users;

import co.techo.adminapi.config.TechoConfig;
import co.techo.adminapi.upstream.UpstreamException;
import co.techo.adminapi.upstream.UpstreamResponses;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

@ApplicationScoped
public class LldapUserDirectory implements UserDirectory {

    static final String USERS_QUERY = "query DirectoryUsers($filters: RequestFilter) "
            + "{ users(filters: $filters) { id email displayName groups { displayName } } }";

    private static final Logger LOG = Logger.getLogger(LldapUserDirectory.class);

    private final LldapClient client;
    private final UpstreamResponses upstream;
    private final TechoConfig.Lldap settings;
    private final AtomicReference<String> sessionToken = new AtomicReference<>();

    LldapUserDirectory(@RestClient LldapClient client, UpstreamResponses upstream, TechoConfig config) {
        this.client = client;
        this.upstream = upstream;
        this.settings = config.lldap();
    }

    @Override
    public List<DirectoryUser> find(Optional<String> group) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("filters", group.map(name -> Map.of("memberOf", name)).orElse(null));
        GraphQlResult result = upstream.read(
                send(new LldapClient.GraphQlQuery(USERS_QUERY, variables)), GraphQlResult.class);
        if (result.failed()) {
            LOG.warnf("lldap respondió con errores de GraphQL: %s", result.errors());
            throw UpstreamException.badGateway();
        }
        return result.data().users().stream().map(LldapUser::toDirectoryUser).toList();
    }

    private Response send(LldapClient.GraphQlQuery query) {
        String token = Optional.ofNullable(sessionToken.get()).orElseGet(this::login);
        Response response = client.query(bearer(token), query);
        if (response.getStatus() != Response.Status.UNAUTHORIZED.getStatusCode()) {
            return response;
        }
        response.close();
        sessionToken.compareAndSet(token, null);
        return client.query(bearer(login()), query);
    }

    private String login() {
        LoginResult result = upstream.read(
                client.login(new LldapClient.Credentials(settings.adminUser(), settings.adminPassword())),
                LoginResult.class);
        if (result.token() == null || result.token().isBlank()) {
            throw UpstreamException.badGateway();
        }
        sessionToken.set(result.token());
        return result.token();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    record LoginResult(String token) {
    }

    record GraphQlResult(Data data, List<GraphQlError> errors) {

        boolean failed() {
            return (errors != null && !errors.isEmpty()) || data == null || data.users() == null;
        }
    }

    record GraphQlError(String message) {
    }

    record Data(List<LldapUser> users) {
    }

    record LldapUser(String id, String email, String displayName, List<LldapGroup> groups) {

        DirectoryUser toDirectoryUser() {
            List<String> names = groups == null
                    ? List.of()
                    : groups.stream().map(LldapGroup::displayName).sorted().toList();
            return new DirectoryUser(id, displayName == null ? "" : displayName, email == null ? "" : email, names);
        }
    }

    record LldapGroup(String displayName) {
    }
}
