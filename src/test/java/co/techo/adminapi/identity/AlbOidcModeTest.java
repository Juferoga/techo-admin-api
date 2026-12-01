package co.techo.adminapi.identity;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import co.techo.adminapi.support.AlbTokens;
import co.techo.adminapi.support.ApiTest;
import co.techo.adminapi.support.Doubles;
import co.techo.adminapi.support.FakeUpstream;
import co.techo.adminapi.support.FakeUpstream.Reply;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import java.security.interfaces.ECPublicKey;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(AlbOidcModeTest.AlbProfile.class)
class AlbOidcModeTest extends ApiTest {


    @Test
    void forgedGatewayHeadersGiveNoAccess() {
        asAdmin().when().get("/session").then().statusCode(401).body("code", equalTo("UNAUTHENTICATED"));
    }

    @Test
    void onlyTheSignedTokenDecidesWhoCallsAndWhatTravelsInside() {
        Doubles.CONTRACTS.reply("GET", "/units", Reply.ok("{}"));
        Map<String, Object> claims = AlbTokens.claims();
        claims.put("name", "Alma Ficticia");

        asMember("intruso", "admins").header("X-Amzn-Oidc-Data", TestKeys.TOKENS.sign(AlbTokens.header(), claims))
                .when().get("/units").then().statusCode(200);

        FakeUpstream.Received forwarded = Doubles.CONTRACTS.onlyRequest();
        assertEquals("admin.demo", forwarded.header("Remote-User"));
        assertEquals("admins", forwarded.header("Remote-Groups"));
        assertEquals("Alma Ficticia", forwarded.header("Remote-Name"));
    }

    @Test
    void aSignedTokenWithoutTheAdminsGroupIsForbidden() {
        Map<String, Object> claims = AlbTokens.claims();
        claims.put("groups", List.of("propietarios"));

        given().header("x-amzn-oidc-data", TestKeys.TOKENS.sign(AlbTokens.header(), claims))
                .when().get("/session").then().statusCode(403);
    }

    public static class AlbProfile implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("techo.identity.provider", "alb-oidc",
                    "techo.identity.alb-arn", AlbTokens.ARN,
                    "techo.identity.oidc-issuer", AlbTokens.ISSUER);
        }

        @Override
        public Set<Class<?>> getEnabledAlternatives() {
            return Set.of(TestKeys.class);
        }
    }

    @Alternative
    @ApplicationScoped
    public static class TestKeys implements AlbPublicKeys {

        static final AlbTokens TOKENS = new AlbTokens();

        @Override
        public Optional<ECPublicKey> find(String keyId) {
            return Optional.of(TOKENS.publicKey());
        }
    }
}
