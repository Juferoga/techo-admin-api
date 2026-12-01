package co.techo.adminapi.identity;

import co.techo.commons.http.HeaderNames;
import co.techo.commons.identity.UserIdentity;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public final class GatewayHeadersIdentityProvider implements IdentityProvider {

    private static final List<String> IDENTITY_HEADERS = List.of(
            HeaderNames.REMOTE_USER, HeaderNames.REMOTE_EMAIL, HeaderNames.REMOTE_NAME, HeaderNames.REMOTE_GROUPS);

    @Override
    public Optional<UserIdentity> identify(Function<String, List<String>> headerValues) {
        if (IDENTITY_HEADERS.stream().anyMatch(name -> valuesOf(headerValues, name).size() > 1)) {
            return Optional.empty();
        }
        return UserIdentity.from(name -> valuesOf(headerValues, name).stream()
                .findFirst()
                .map(HeaderText::decode)
                .orElse(null));
    }

    private static List<String> valuesOf(Function<String, List<String>> headerValues, String name) {
        List<String> values = headerValues.apply(name);
        return values == null ? List.of() : values;
    }
}
