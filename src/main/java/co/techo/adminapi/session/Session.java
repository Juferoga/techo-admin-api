package co.techo.adminapi.session;

import co.techo.commons.identity.UserIdentity;
import java.util.List;

public record Session(String userId, String name, String email, List<String> groups) {

    static Session of(UserIdentity user) {
        return new Session(user.userId(), user.name(), user.email(), user.groups().stream().sorted().toList());
    }
}
