package co.techo.adminapi.users;

import java.util.List;

public record DirectoryUser(String userId, String name, String email, List<String> groups) {
}
