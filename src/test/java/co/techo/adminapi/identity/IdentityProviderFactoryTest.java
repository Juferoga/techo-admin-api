package co.techo.adminapi.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.config.TechoConfig;
import co.techo.adminapi.support.AlbTokens;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class IdentityProviderFactoryTest {

    private final List<String> regions = new ArrayList<>();

    @ParameterizedTest
    @ValueSource(strings = {"local", "dev"})
    void trustsGatewayHeadersInDevelopmentEnvironments(String environment) {
        assertInstanceOf(GatewayHeadersIdentityProvider.class,
                create("gateway-headers", environment, null, null));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"staging", "prod", "qa"})
    void refusesToTrustGatewayHeadersAnywhereElse(String environment) {
        assertRefused("gateway-headers", environment, null, null, "APP_ENV es local o dev");
    }

    @Test
    void validatesSignedTokensInProductionWithKeysOfTheBalancerRegion() {
        assertInstanceOf(AlbOidcIdentityProvider.class,
                create("alb-oidc", "prod", AlbTokens.ARN, AlbTokens.ISSUER));
        assertEquals(List.of("us-east-1"), regions);
    }

    @Test
    void refusesToStartWithAnIncompleteOrUnknownConfiguration() {
        assertRefused("", "local", null, null, "IDENTITY_PROVIDER");
        assertRefused("remote-user", "local", null, null, "IDENTITY_PROVIDER");
        assertRefused("alb-oidc", "prod", null, AlbTokens.ISSUER, "ALB_ARN");
        assertRefused("alb-oidc", "prod", AlbTokens.ARN, null, "OIDC_ISSUER");
        assertRefused("alb-oidc", "prod", "arn:aws:iam::123456789012:role/x", AlbTokens.ISSUER, "ALB_ARN");
    }

    private void assertRefused(String provider, String environment, String arn, String issuer, String reason) {
        IllegalStateException refusal =
                assertThrows(IllegalStateException.class, () -> create(provider, environment, arn, issuer));
        assertTrue(refusal.getMessage().contains(reason), refusal.getMessage());
    }

    private IdentityProvider create(String provider, String environment, String arn, String issuer) {
        return IdentityProviderFactory.create(
                new Settings(provider, Optional.ofNullable(arn), Optional.ofNullable(issuer)),
                Optional.ofNullable(environment),
                region -> {
                    regions.add(region);
                    return keyId -> Optional.empty();
                });
    }

    record Settings(String provider, Optional<String> albArn, Optional<String> oidcIssuer)
            implements TechoConfig.Identity {
    }
}
