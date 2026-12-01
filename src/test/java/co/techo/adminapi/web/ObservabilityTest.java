package co.techo.adminapi.web;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream.Reply;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.junit.QuarkusTest;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@QuarkusTest
class ObservabilityTest extends ApiTest {

    private final Logger accessLogger = Logger.getLogger(AccessLog.CATEGORY);
    private final List<String> lines = new CopyOnWriteArrayList<>();
    private final Handler collector = new Handler() {
        @Override
        public void publish(LogRecord record) {
            lines.add(record.getMessage());
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeEach
    void collectAccessLines() {
        accessLogger.addHandler(collector);
    }

    @AfterEach
    void stopCollecting() {
        accessLogger.removeHandler(collector);
    }

    @Test
    void writesOneJsonLinePerRequestWithTheRouteTemplateAndNothingPersonal() throws InterruptedException {
        Doubles.CONTRACTS.reply("GET", "/units/" + UNIT_ID, Reply.ok("{}"));
        given().header("X-Request-Id", "silencio-1").when().get("/health").then().statusCode(200);
        given().header("X-Request-Id", "silencio-2").when().get("/metrics").then().statusCode(200);

        asAdmin().header("X-Request-Id", "registro-1").queryParam("tenantUserId", "inquilino.demo")
                .when().get("/units/" + UNIT_ID).then().statusCode(200);
        given().header("X-Request-Id", "registro-2").when().get("/units/" + UNIT_ID).then().statusCode(401);
        given().header("X-Request-Id", "registro-3").when().get("/error").then().statusCode(404);
        given().header("X-Request-Id", "registro-4").when().get("/metrics/inquilino.demo").then().statusCode(404);

        List<JsonNode> entries = awaitEntries(4);
        assertEquals(List.of("registro-1 GET /units/{id} 200", "registro-2 GET /units/{id} 401",
                        "registro-3 GET unmatched 404", "registro-4 GET unmatched 404"),
                entries.stream()
                        .map(entry -> String.join(" ", entry.path("requestId").asText(),
                                entry.path("method").asText(), entry.path("route").asText(),
                                entry.path("status").asText()))
                        .sorted()
                        .toList());
        for (JsonNode entry : entries) {
            Set<String> fields = new TreeSet<>();
            entry.fieldNames().forEachRemaining(fields::add);
            assertEquals(Set.of("requestId", "method", "route", "status", "durationMs"), fields);
            assertTrue(entry.path("durationMs").isIntegralNumber());
        }
        String everything = String.join("\n", lines);
        assertFalse(everything.contains(UNIT_ID) || everything.contains(".demo"), everything);
        assertFalse(everything.contains("silencio"), everything);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/error", "/q/health", "/health/otra", "/metrics/otra"})
    void unknownRoutesAreNotFoundProblems(String path) {
        given().when().get(path).then()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("code", equalTo("NOT_FOUND"))
                .body("instance", equalTo(path));
    }

    @Test
    void measuresReadsAndWritesOfEachServiceAsDifferentClients() {
        asAdmin().when().get("/buildings");
        asAdmin().when().get("/invoices");
        asAdmin().when().get("/maintenance-requests");
        asAdmin().contentType("application/json").body("{}").when().post("/buildings");
        asAdmin().contentType("application/json").body("{}").when().post("/invoices/generation");

        given().when().get("/metrics").then()
                .body(containsString("clientName=\"contracts-reads\""))
                .body(containsString("clientName=\"contracts-writes\""))
                .body(containsString("clientName=\"payments-reads\""))
                .body(containsString("clientName=\"payments-writes\""))
                .body(containsString("clientName=\"maintenance-reads\""));
    }

    private List<JsonNode> awaitEntries(int expected) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        while (lines.size() < expected && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        List<JsonNode> entries = new ArrayList<>();
        for (String line : lines) {
            try {
                entries.add(new ObjectMapper().readTree(line));
            } catch (JsonProcessingException invalid) {
                throw new UncheckedIOException(invalid);
            }
        }
        return entries;
    }
}
