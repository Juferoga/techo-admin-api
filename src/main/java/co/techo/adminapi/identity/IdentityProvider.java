package co.techo.adminapi.identity;

import co.techo.commons.identity.UserIdentity;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public interface IdentityProvider {

    Optional<UserIdentity> identify(Function<String, List<String>> headerValues);
}
