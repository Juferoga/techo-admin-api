package co.techo.adminapi.upstream;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream.Reply;
import io.quarkus.test.junit.QuarkusTest;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@QuarkusTest
class UpstreamFailureTest extends ApiTest {

    @ParameterizedTest
    @CsvSource({"400, Solicitud incorrecta", "404, No encontrado", "409, Conflicto", "422, Contenido no procesable"})
    void relaysDomainRejectionsOfTheServices(int status, String title) {
        Doubles.MAINTENANCE.reply("GET", "/requests/" + UNIT_ID, Reply.json(status, """
                {"type":"about:blank","title":"x","status":%d,"detail":"La solicitud ya está cerrada.",
                 "instance":"/requests/interno","code":"REQUEST_CLOSED","requestId":"otro",
                 "errors":[{"field":"status","message":"No permitido"},{"field":""}]}""".formatted(status)));

        asAdmin().header("X-Request-Id", "rechazo-1").when().get("/maintenance-requests/" + UNIT_ID).then()
                .statusCode(status)
                .contentType("application/problem+json")
                .body("title", equalTo(title))
                .body("code", equalTo("REQUEST_CLOSED"))
                .body("detail", equalTo("La solicitud ya está cerrada."))
                .body("instance", equalTo("/maintenance-requests/" + UNIT_ID))
                .body("requestId", equalTo("rechazo-1"))
                .body("errors", hasSize(1));
    }

    @Test
    void givesAGenericProblemWhenARejectionHasNoProblemBody() {
        Doubles.CONTRACTS.reply("GET", "/units/" + UNIT_ID, new Reply(404, "text/html", "<h1>nada</h1>", 0));

        asAdmin().when().get("/units/" + UNIT_ID).then()
                .statusCode(404)
                .body("code", equalTo("NOT_FOUND"))
                .body("detail", equalTo("El servicio rechazó la solicitud."));
    }

    @ParameterizedTest
    @ValueSource(ints = {302, 401, 403, 500, 501})
    void hidesUnexpectedAnswersBehindABadGateway(int status) {
        Doubles.CONTRACTS.reply("GET", "/units", Reply.json(status, "{\"detail\":\"traza interna\"}"));

        asAdmin().when().get("/units").then()
                .statusCode(502)
                .body("code", equalTo("UPSTREAM_ERROR"))
                .body(not(containsString("traza interna")));

        assertEquals(1, Doubles.CONTRACTS.received().size());
    }

    @Test
    void retriesReadsAfterATransientFailure() {
        Doubles.PAYMENTS.replyInOrder("GET", "/invoices",
                Reply.empty(503), Reply.dropConnection(), Reply.ok("{\"items\":[]}"));

        asAdmin().when().get("/invoices").then().statusCode(200);

        assertEquals(3, Doubles.PAYMENTS.received().size());
    }

    @Test
    void neverRetriesWrites() {
        Doubles.PAYMENTS.reply("POST", "/invoices/generation", Reply.empty(503));

        asAdmin().contentType("application/json").body("{\"period\":\"2026-12\"}")
                .when().post("/invoices/generation").then()
                .statusCode(503)
                .body("code", equalTo("UPSTREAM_ERROR"));

        assertEquals(1, Doubles.PAYMENTS.received().size());
    }

    @Test
    void stopsWaitingForASlowDependencyBeforeItAnswers() {
        Doubles.PAYMENTS.reply("POST", "/invoices/generation", Reply.ok("{}").delayed(6_000));
        long startedAt = System.nanoTime();

        asAdmin().contentType("application/json").body("{\"period\":\"2026-12\"}")
                .when().post("/invoices/generation").then()
                .statusCode(503)
                .body("code", equalTo("UPSTREAM_ERROR"));

        assertTrue(Duration.ofNanos(System.nanoTime() - startedAt).toMillis() < 4_000);
    }

    @Test
    void stopsCallingADependencyThatKeepsFailing() {
        Doubles.CONTRACTS.reply("GET", "/ipc-rates", Reply.empty(500));
        for (int attempt = 0; attempt < 8; attempt++) {
            asAdmin().when().get("/ipc-rates").then().statusCode(502);
        }

        asAdmin().when().get("/ipc-rates").then().statusCode(503).body("code", equalTo("UPSTREAM_ERROR"));

        assertEquals(8, Doubles.CONTRACTS.received().size());
    }

    @Test
    void businessRejectionsDoNotOpenTheCircuit() {
        Doubles.CONTRACTS.reply("GET", "/leases/" + UNIT_ID, Reply.json(404, "{}"));
        for (int attempt = 0; attempt < 12; attempt++) {
            asAdmin().when().get("/leases/" + UNIT_ID).then().statusCode(404);
        }

        assertEquals(12, Doubles.CONTRACTS.received().size());
    }
}
