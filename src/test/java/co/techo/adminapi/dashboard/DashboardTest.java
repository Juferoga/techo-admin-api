package co.techo.adminapi.dashboard;

import static org.hamcrest.Matchers.equalTo;

import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream;
import co.techo.adminapi.support.FakeUpstream.Reply;
import io.quarkus.test.junit.QuarkusTest;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@QuarkusTest
class DashboardTest extends ApiTest {

    @BeforeEach
    void stubServices() {
        Doubles.CONTRACTS.on("GET", "/units",
                countByStatus(Map.of("AVAILABLE", 4, "LEASED", 7, "UNDER_REPAIR", 2)));
        Doubles.MAINTENANCE.on("GET", "/requests",
                countByStatus(Map.of("OPEN", 3, "ASSIGNED", 1, "IN_PROGRESS", 5)));
        Doubles.PAYMENTS.on("GET", "/invoices", request -> request.queryParts().contains("page=0")
                ? invoices(100, 1000, 101)
                : invoices(1, 250_000, 101));
    }

    @Test
    void addsUpUnitsOverdueBalanceAndOpenMaintenance() {
        asAdmin().when().get("/dashboard").then()
                .statusCode(200)
                .body("units.total", equalTo(13))
                .body("units.available", equalTo(4))
                .body("units.leased", equalTo(7))
                .body("units.underRepair", equalTo(2))
                .body("overdue.count", equalTo(101))
                .body("overdue.amount", equalTo(350_000))
                .body("maintenance.open", equalTo(3))
                .body("maintenance.assigned", equalTo(1))
                .body("maintenance.inProgress", equalTo(5));
    }

    @Test
    void reportsZeroWhenNothingIsOverdue() {
        Doubles.PAYMENTS.reply("GET", "/invoices", invoices(0, 0, 0));

        asAdmin().when().get("/dashboard").then()
                .statusCode(200)
                .body("overdue.count", equalTo(0))
                .body("overdue.amount", equalTo(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"total\":1}", "{\"items\":[{}],\"total\":1}", "null", "no es json"})
    void failsInsteadOfShowingNumbersFromAnIncompleteAnswer(String body) {
        Doubles.PAYMENTS.reply("GET", "/invoices", Reply.ok(body));

        asAdmin().when().get("/dashboard").then().statusCode(502).body("code", equalTo("UPSTREAM_ERROR"));
    }

    @Test
    void failsWhenAServiceRejectsTheQuery() {
        Doubles.CONTRACTS.reply("GET", "/units", Reply.json(400, "{}"));

        asAdmin().when().get("/dashboard").then().statusCode(502);
    }

    private static Function<FakeUpstream.Received, Reply> countByStatus(
            Map<String, Integer> totals) {
        return request -> totals.entrySet().stream()
                .filter(entry -> request.queryParts().contains("status=" + entry.getKey())
                        && request.queryParts().contains("size=1"))
                .findFirst()
                .map(entry -> Reply.ok("{\"items\":[],\"page\":0,\"size\":1,\"total\":" + entry.getValue() + "}"))
                .orElse(Reply.json(400, "{}"));
    }

    private static Reply invoices(int items, long pendingAmount, int total) {
        String content = IntStream.range(0, items)
                .mapToObj(index -> "{\"status\":\"OVERDUE\",\"pendingAmount\":" + pendingAmount + "}")
                .collect(Collectors.joining(","));
        return Reply.ok("{\"items\":[" + content + "],\"page\":0,\"size\":100,\"total\":" + total + "}");
    }
}
