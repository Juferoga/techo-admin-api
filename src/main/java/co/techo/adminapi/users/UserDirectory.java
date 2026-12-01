package co.techo.adminapi.users;

import java.util.List;
import java.util.Optional;

public interface UserDirectory {

    List<DirectoryUser> find(Optional<String> group);
}
