package co.techo.adminapi.users;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream;
import co.techo.adminapi.support.FakeUpstream.Reply;
import io.quarkus.test.junit.QuarkusTest;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@QuarkusTest
class UsersTest extends ApiTest {

    private static final String DIRECTORY = """
            {"data":{"users":[
              {"id":"tecnico.demo","email":"tecnico.demo@techo.test","displayName":"Tomas Supuesto",
               "groups":[{"displayName":"tecnicos"}]},
              {"id":"admin.demo","email":"admin.demo@techo.test","displayName":"Alma Ficticia",
               "groups":[{"displayName":"propietarios"},{"displayName":"admins"}]},
              {"id":"sin.nombre","email":"sin.nombre@techo.test","displayName":"","groups":[]}
            ]}}""";

    private final AtomicReference<String> validToken = new AtomicReference<>();

    @BeforeEach
    void stubDirectory() {
        validToken.set("token-" + UUID.randomUUID());
        Doubles.LLDAP.on("POST", "/auth/simple/login", request ->
                Reply.ok("{\"token\":\"" + validToken.get() + "\",\"refreshToken\":\"renovar\"}"));
        directoryAnswers(Reply.ok(DIRECTORY));
    }

    @Test
    void listsUsersOfTheDirectorySortedAndPaged() {
        asAdmin().queryParam("size", 2).when().get("/users").then()
                .statusCode(200)
                .body("items.userId", contains("admin.demo", "sin.nombre"))
                .body("items[0].name", equalTo("Alma Ficticia"))
                .body("items[0].email", equalTo("admin.demo@techo.test"))
                .body("items[0].groups", contains("admins", "propietarios"))
                .body("page", equalTo(0))
                .body("size", equalTo(2))
                .body("total", equalTo(3));
        asAdmin().queryParam("page", 1).queryParam("size", 2).when().get("/users").then()
                .body("items.userId", contains("tecnico.demo"));
        asAdmin().queryParam("page", 9).when().get("/users").then().body("items", empty());

        FakeUpstream.Received query = graphqlRequests().getLast();
        assertTrue(query.body().contains("\"filters\":null"), query.body());
        assertTrue(query.body().contains("users(filters: $filters)"), query.body());
    }

    @Test
    void asksTheDirectoryForTheMembersOfAGroup() {
        asAdmin().queryParam("group", "tecnicos").header("X-Request-Id", "usuarios-1")
                .when().get("/users").then().statusCode(200);

        FakeUpstream.Received query = graphqlRequests().getLast();
        assertTrue(query.body().contains("\"filters\":{\"memberOf\":\"tecnicos\"}"), query.body());
        assertEquals("usuarios-1", query.header("X-Request-Id"));
        assertNull(query.header("Remote-User"));
    }

    @Test
    void signsInAgainOnlyWhenTheSessionStopsBeingValid() {
        asAdmin().when().get("/users").then().statusCode(200);
        long loginsAfterFirstCall = logins();
        asAdmin().when().get("/users").then().statusCode(200);
        assertEquals(loginsAfterFirstCall, logins());

        validToken.set("token-renovado");
        asAdmin().when().get("/users").then().statusCode(200);

        assertEquals(loginsAfterFirstCall + 1, logins());
        assertEquals("Bearer token-renovado", graphqlRequests().getLast().header("Authorization"));
        assertTrue(Doubles.LLDAP.received().stream()
                .filter(request -> request.path().equals("/auth/simple/login"))
                .allMatch(request -> request.body().equals("{\"username\":\"admin\",\"password\":\"toy-password\"}")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"errors\":[{\"message\":\"Unknown field\"}]}", "{\"data\":null}", "{}"})
    void reportsDirectoryErrorsAsABadGateway(String body) {
        directoryAnswers(Reply.ok(body));

        asAdmin().when().get("/users").then().statusCode(502).body("code", equalTo("UPSTREAM_ERROR"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"401", "200"})
    void reportsAFailedSignInAsABadGateway(int status) {
        validToken.set("token-nuevo-" + status);
        Doubles.LLDAP.reply("POST", "/auth/simple/login", Reply.json(status, "{}"));

        asAdmin().when().get("/users").then().statusCode(502);
    }

    @Test
    void validatesThePageBeforeAskingTheDirectory() {
        asAdmin().queryParam("size", 101).when().get("/users").then()
                .statusCode(400)
                .body("errors[0].field", equalTo("size"));

        assertTrue(Doubles.LLDAP.received().isEmpty());
    }

    private void directoryAnswers(Reply reply) {
        Doubles.LLDAP.on("POST", "/api/graphql", request ->
                ("Bearer " + validToken.get()).equals(request.header("Authorization"))
                        ? reply
                        : new Reply(401, "text/plain; charset=utf-8", "Invalid JWT", 0));
    }

    private static List<FakeUpstream.Received> graphqlRequests() {
        return Doubles.LLDAP.received().stream().filter(request -> request.path().equals("/api/graphql")).toList();
    }

    private static long logins() {
        return Doubles.LLDAP.received().stream()
                .filter(request -> request.path().equals("/auth/simple/login"))
                .count();
    }
}
