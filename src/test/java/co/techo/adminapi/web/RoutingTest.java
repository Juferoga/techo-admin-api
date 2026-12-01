package co.techo.adminapi.web;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Directory;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream;
import co.techo.adminapi.support.FakeUpstream.Reply;
import co.techo.adminapi.support.Route;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@QuarkusTest
class RoutingTest extends ApiTest {

    @Test
    void forwardsEveryContractRouteWithItsQueryBodyAndResponse() {
        for (Route route : Route.all()) {
            Doubles.all().forEach(FakeUpstream::reset);
            Directory.withTechnician();
            String answer = route.status() == 204 ? "" : "{\"route\":\"" + route + "\",\"percentage\":9.28}";
            route.upstream().reply(route.method(), route.upstreamPath(), Reply.json(route.status(), answer));

            Response response = call(asAdmin(), route);

            assertEquals(route.status(), response.statusCode(), route.toString());
            assertEquals(answer, response.body().asString(), route.toString());
            FakeUpstream.Received forwarded = route.upstream().onlyRequest();
            assertEquals(route.body() == null ? "" : route.body(), forwarded.body(), route.toString());
            List<String> expectedQuery = route.query() == null ? List.of() : List.of(route.query().split("&"));
            List<String> forwardedQuery = forwarded.queryParts().stream()
                    .map(part -> URLDecoder.decode(part, StandardCharsets.UTF_8))
                    .toList();
            assertEquals(expectedQuery.stream().sorted().toList(), forwardedQuery.stream().sorted().toList(),
                    route.toString());
        }
    }

    @Test
    void everyRouteRejectsUsersOutsideTheAdminsGroupBeforeCallingAnyone() {
        for (Route route : Route.all()) {
            Response response = call(asMember("propietario.demo", "propietarios,inquilinos,tecnicos"), route);

            assertEquals(403, response.statusCode(), route.toString());
            assertEquals("FORBIDDEN", response.jsonPath().getString("code"), route.toString());
        }
        assertTrue(Doubles.all().stream().allMatch(upstream -> upstream.received().isEmpty()));
    }

    @Test
    void aFilterValueCannotAddParametersToTheUpstreamQuery() {
        Doubles.CONTRACTS.reply("GET", "/leases", Reply.ok("{}"));
        String hostile = "a&status=ACTIVE#x {unitId} %26 +ñ";

        asAdmin().queryParam("tenantUserId", hostile).queryParam("desconocido", "1")
                .when().get("/leases").then().statusCode(200);

        List<String> forwarded = Doubles.CONTRACTS.onlyRequest().queryParts();
        assertEquals(1, forwarded.size(), forwarded.toString());
        assertEquals("tenantUserId=" + hostile, URLDecoder.decode(forwarded.getFirst(), StandardCharsets.UTF_8));
    }

    @Test
    void overdueEvaluationAcceptsAnEmptyBody() {
        Doubles.PAYMENTS.reply("POST", "/invoices/overdue-evaluation", Reply.ok("{\"evaluated\":0,\"overdue\":0}"));

        asAdmin().when().post("/invoices/overdue-evaluation").then().statusCode(200);

        assertEquals("{}", Doubles.PAYMENTS.onlyRequest().body());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "[]", "\"texto\"", "{} {}"})
    void rejectsBodiesThatAreNotAJsonObject(String body) {
        asAdmin().contentType("application/json").body(body).when().post("/buildings").then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("code", equalTo("VALIDATION_ERROR"))
                .body("errors[0].field", equalTo("body"));

        assertTrue(Doubles.CONTRACTS.received().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/units/abc", "/units/%2E%2E", "/invoices/1%2F..%2Fpayments",
            "/leases/1/documents/x/download-url",
            "/no-existe"})
    void unknownPathsAndMalformedIdsAreNotForwarded(String path) {
        asAdmin().urlEncodingEnabled(false).when().get(path).then()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("code", equalTo("NOT_FOUND"));

        assertTrue(Doubles.all().stream().allMatch(upstream -> upstream.received().isEmpty()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/ipc-rates/x", "/late-fee-rates/2026-13-99"})
    void malformedKeysOfWritesAreNotForwarded(String path) {
        asAdmin().contentType("application/json").body("{}").when().put(path).then().statusCode(404);

        assertTrue(Doubles.all().stream().allMatch(upstream -> upstream.received().isEmpty()));
    }

    @Test
    void frameworkRejectionsAreAlsoProblems() {
        asAdmin().when().delete("/session").then().statusCode(405).body("code", equalTo("METHOD_NOT_ALLOWED"));
        asAdmin().contentType("text/plain").body("{}").when().post("/buildings").then()
                .statusCode(415)
                .body("code", equalTo("UNSUPPORTED_MEDIA_TYPE"));
    }

    private static Response call(RequestSpecification request, Route route) {
        if (route.query() != null) {
            for (String part : route.query().split("&")) {
                String[] pair = part.split("=", 2);
                request.queryParam(pair[0], pair[1]);
            }
        }
        if (route.body() != null) {
            request.contentType("application/json").body(route.body().getBytes(StandardCharsets.UTF_8));
        }
        return request.when().request(route.method(), route.path());
    }
}
