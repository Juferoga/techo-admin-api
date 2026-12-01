package co.techo.adminapi.users;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Path("/users")
@Produces(MediaType.APPLICATION_JSON)
public class UsersResource {

    private final UserDirectory directory;

    UsersResource(UserDirectory directory) {
        this.directory = directory;
    }

    @GET
    public Page<DirectoryUser> list(
            @QueryParam("group") String group,
            @QueryParam("page") String page,
            @QueryParam("size") String size) {
        PageRequest request = PageRequest.parse(page, size);
        List<DirectoryUser> users = directory.find(Optional.ofNullable(group)).stream()
                .sorted(Comparator.comparing(DirectoryUser::userId))
                .toList();
        List<DirectoryUser> items = users.stream().skip(request.offset()).limit(request.size()).toList();
        return Page.of(items, request, users.size());
    }
}
