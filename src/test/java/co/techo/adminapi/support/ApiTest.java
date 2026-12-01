package co.techo.adminapi.support;

import static io.restassured.RestAssured.given;

import io.quarkus.test.common.QuarkusTestResource;
import io.restassured.specification.RequestSpecification;
import io.smallrye.faulttolerance.api.CircuitBreakerMaintenance;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;

@QuarkusTestResource(Doubles.class)
public abstract class ApiTest {

    public static final String UNIT_ID = "11111111-1111-4111-8111-111111111111";
    public static final String OTHER_ID = "22222222-2222-4222-8222-222222222222";

    @Inject
    CircuitBreakerMaintenance circuitBreakers;

    @BeforeEach
    void resetDoubles() {
        Doubles.all().forEach(FakeUpstream::reset);
        circuitBreakers.resetAll();
    }

    protected static RequestSpecification asAdmin() {
        return asMember("admin.demo", "admins");
    }

    protected static RequestSpecification asMember(String userId, String groups) {
        return given()
                .header("Remote-User", userId)
                .header("Remote-Email", userId + "@techo.test")
                .header("Remote-Name", "Alma Ficticia")
                .header("Remote-Groups", groups);
    }
}
