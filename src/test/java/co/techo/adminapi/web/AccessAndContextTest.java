package co.techo.adminapi.web;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream;
import co.techo.adminapi.support.FakeUpstream.Reply;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.Header;
import io.restassured.http.Headers;
import java.io.IOException;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class AccessAndContextTest extends ApiTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String TRACEPARENT = "00-" + TRACE_ID + "-00f067aa0ba902b7-01";

    @TestHTTPResource("/")
    URL base;

    @BeforeEach
    void stubUnits() {
        Doubles.CONTRACTS.reply("GET", "/units", Reply.ok("{\"items\":[],\"page\":0,\"size\":20,\"total\":0}"));
    }

    @Test
    void healthAndMetricsDoNotNeedAnIdentity() {
        given().when().get("/health").then().statusCode(200).body(equalTo("{\"status\":\"UP\"}"));
        given().when().get("/metrics").then().statusCode(200).body(containsString("jvm_memory_used_bytes"));
    }

    @Test
    void requestsWithoutIdentityGetAProblemWithTheirRequestId() {
        given().header("X-Request-Id", "sin-sesion-1").when().get("/units").then()
                .statusCode(401)
                .contentType("application/problem+json")
                .header("X-Request-Id", "sin-sesion-1")
                .body("type", equalTo("about:blank"))
                .body("title", equalTo("No autorizado"))
                .body("status", equalTo(401))
                .body("code", equalTo("UNAUTHENTICATED"))
                .body("instance", equalTo("/units"))
                .body("requestId", equalTo("sin-sesion-1"));

        assertTrue(Doubles.CONTRACTS.received().isEmpty());
    }

    @Test
    void repeatedIdentityHeadersAreNotMerged() {
        given().headers(new Headers(
                        new Header("Remote-User", "inquilino.demo"),
                        new Header("Remote-Groups", "inquilinos"),
                        new Header("Remote-Groups", "admins")))
                .when().get("/units").then().statusCode(401);
    }

    @Test
    void sessionDescribesTheAdministrator() {
        asMember("admin.demo", "propietarios, admins").when().get("/session").then()
                .statusCode(200)
                .body("userId", equalTo("admin.demo"))
                .body("name", equalTo("Alma Ficticia"))
                .body("email", equalTo("admin.demo@techo.test"))
                .body("groups", contains("admins", "propietarios"));
    }

    @Test
    void propagatesTheValidatedIdentityAndTheTraceToServices() {
        asMember("admin.demo", "admins")
                .header("X-Request-Id", "req-123")
                .header("traceparent", TRACEPARENT)
                .header("tracestate", "techo=1")
                .header("X-Client", "web")
                .header("X-Api-Key", "no-debe-viajar")
                .header("Cookie", "sesion=no-debe-viajar")
                .when().get("/units").then().statusCode(200).header("X-Request-Id", "req-123");

        FakeUpstream.Received forwarded = Doubles.CONTRACTS.onlyRequest();
        assertEquals("admin.demo", forwarded.header("Remote-User"));
        assertEquals("admin.demo@techo.test", forwarded.header("Remote-Email"));
        assertEquals("Alma Ficticia", forwarded.header("Remote-Name"));
        assertEquals("admins", forwarded.header("Remote-Groups"));
        assertEquals("req-123", forwarded.header("X-Request-Id"));
        assertEquals("techo=1", forwarded.header("tracestate"));
        assertEquals("web", forwarded.header("X-Client"));
        assertTrue(forwarded.header("traceparent").startsWith("00-" + TRACE_ID + "-"));
        assertNotEquals(TRACEPARENT, forwarded.header("traceparent"));
        assertNull(forwarded.header("X-Api-Key"));
        assertNull(forwarded.header("Cookie"));
    }

    @Test
    void replacesMissingOrInvalidContext() {
        String requestId = asAdmin()
                .header("X-Request-Id", "no válido")
                .header("traceparent", TRACEPARENT)
                .header("tracestate", "a=" + "x".repeat(250) + ",b=" + "y".repeat(260))
                .when().get("/units").then()
                .statusCode(200)
                .header("X-Request-Id", matchesPattern("[0-9a-f-]{36}"))
                .extract().header("X-Request-Id");

        FakeUpstream.Received forwarded = Doubles.CONTRACTS.onlyRequest();
        assertEquals(requestId, forwarded.header("X-Request-Id"));
        assertEquals("admin", forwarded.header("X-Client"));
        assertNull(forwarded.header("tracestate"));
    }

    @Test
    void lowercaseHeadersWithAccentedNamesKeepTheirUtf8Bytes() throws IOException {
        String session = rawRequest("/session", "Íñigo Pérez Ficticio");
        rawRequest("/units", "Íñigo Pérez Ficticio");

        assertTrue(session.contains("\"name\":\"Íñigo Pérez Ficticio\""), session);
        String forwarded = Doubles.CONTRACTS.onlyRequest().header("Remote-Name");
        assertEquals("Íñigo Pérez Ficticio",
                new String(forwarded.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));
    }

    private String rawRequest(String path, String name) throws IOException {
        try (Socket socket = new Socket(base.getHost(), base.getPort())) {
            socket.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: " + base.getHost()
                    + "\r\nConnection: close\r\nremote-user: admin.demo\r\nremote-groups: admins\r\nremote-name: "
                    + name + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
