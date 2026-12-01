package co.techo.adminapi.maintenance;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Directory;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream.Reply;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@QuarkusTest
class TechnicianAssignmentTest extends ApiTest {

    private static final String ASSIGNMENT_PATH = "/requests/" + UNIT_ID + "/assignment";

    @BeforeEach
    void stubServices() {
        Directory.withTechnician();
        Doubles.MAINTENANCE.reply("POST", ASSIGNMENT_PATH, Reply.ok("{\"status\":\"ASSIGNED\"}"));
    }

    @Test
    void assignsOnlyTheTechnicianThatWasChecked() {
        assign("{\"technicianUserId\":\"inquilino.demo\",\"technicianUserId\":\"tecnico.demo\",\"otro\":1}")
                .statusCode(200)
                .body("status", equalTo("ASSIGNED"));

        assertEquals("{\"technicianUserId\":\"tecnico.demo\"}", Doubles.MAINTENANCE.onlyRequest().body());
        assertTrue(Doubles.LLDAP.received().getLast().body().contains("\"filters\":{\"memberOf\":\"tecnicos\"}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"inquilino.demo", "no.existe", "TECNICO.DEMO"})
    void rejectsUsersThatAreNotTechniciansOfTheDirectory(String userId) {
        assign("{\"technicianUserId\":\"" + userId + "\"}")
                .statusCode(422)
                .contentType("application/problem+json")
                .body("code", equalTo("TECHNICIAN_NOT_VALID"));

        assertTrue(Doubles.MAINTENANCE.received().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"technicianUserId\":\" \"}", "{\"technicianUserId\":7}"})
    void asksForTheTechnicianBeforeLookingAnyoneUp(String body) {
        assign(body).statusCode(400).body("errors[0].field", equalTo("technicianUserId"));

        assertTrue(Doubles.LLDAP.received().isEmpty());
        assertTrue(Doubles.MAINTENANCE.received().isEmpty());
    }

    static Stream<Arguments> brokenDirectories() {
        return Stream.of(
                Arguments.of("/api/graphql", Reply.empty(500)),
                Arguments.of("/api/graphql", Reply.empty(503)),
                Arguments.of("/api/graphql", Reply.dropConnection()),
                Arguments.of("/api/graphql", Reply.ok("{}").delayed(900)),
                Arguments.of("/api/graphql", Reply.ok("{\"errors\":[{\"message\":\"fallo\"}]}")),
                Arguments.of("/api/graphql", Reply.json(401, "{}")));
    }

    @ParameterizedTest
    @MethodSource("brokenDirectories")
    void assignsNothingWhileTheDirectoryCannotAnswer(String path, Reply reply) {
        Doubles.LLDAP.reply("POST", path, reply);

        assign("{\"technicianUserId\":\"tecnico.demo\"}")
                .statusCode(503)
                .body("code", equalTo("UPSTREAM_ERROR"));

        assertTrue(Doubles.MAINTENANCE.received().isEmpty());
    }

    private ValidatableResponse assign(String body) {
        return asAdmin().contentType("application/json").body(body)
                .when().post("/maintenance-requests/" + UNIT_ID + "/assignment").then();
    }
}
