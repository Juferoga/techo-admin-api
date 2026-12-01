package co.techo.adminapi.identity;

import co.techo.adminapi.config.TechoConfig;
import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.time.Clock;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jboss.logging.Logger;

@ApplicationScoped
public class IdentityProviderFactory {

    public static final String GATEWAY_HEADERS = "gateway-headers";
    public static final String ALB_OIDC = "alb-oidc";
    public static final String ALB_CLIENT = "alb-admin";

    private static final Set<String> GATEWAY_ENVIRONMENTS = Set.of("local", "dev");
    private static final Logger LOG = Logger.getLogger(IdentityProviderFactory.class);
    private static final Pattern ALB_ARN =
            Pattern.compile("arn:aws:elasticloadbalancing:([a-z]{2}(?:-[a-z]+)+-[0-9]):[0-9]{12}:loadbalancer/app/.+");

    @Produces
    @Singleton
    @Startup
    IdentityProvider identityProvider(TechoConfig config, Instance<AlbPublicKeys> replacementKeys) {
        IdentityProvider provider = create(config.identity(), config.environment(), region -> replacementKeys.isResolvable()
                ? replacementKeys.get()
                : new HttpAlbPublicKeys(HttpAlbPublicKeys.regionalEndpoint(region)));
        LOG.infof("admin-api usa el proveedor de identidad %s en el ambiente %s",
                config.identity().provider(), config.environment().orElse("sin definir"));
        return provider;
    }

    static IdentityProvider create(TechoConfig.Identity identity, Optional<String> environment,
            Function<String, AlbPublicKeys> keysForRegion) {
        return switch (identity.provider()) {
            case GATEWAY_HEADERS -> gatewayHeaders(environment);
            case ALB_OIDC -> albOidc(identity, keysForRegion);
            default -> throw new IllegalStateException(
                    "IDENTITY_PROVIDER debe ser " + GATEWAY_HEADERS + " o " + ALB_OIDC);
        };
    }

    private static IdentityProvider gatewayHeaders(Optional<String> environment) {
        if (environment.filter(GATEWAY_ENVIRONMENTS::contains).isEmpty()) {
            throw new IllegalStateException(
                    "Con " + GATEWAY_HEADERS + " la API solo arranca si APP_ENV es local o dev");
        }
        return new GatewayHeadersIdentityProvider();
    }

    private static IdentityProvider albOidc(
            TechoConfig.Identity identity, Function<String, AlbPublicKeys> keysForRegion) {
        String arn = identity.albArn().orElseThrow(() -> missing("ALB_ARN"));
        String issuer = identity.oidcIssuer().orElseThrow(() -> missing("OIDC_ISSUER"));
        Matcher matcher = ALB_ARN.matcher(arn);
        if (!matcher.matches()) {
            throw new IllegalStateException("ALB_ARN no es el ARN de un Application Load Balancer");
        }
        return new AlbOidcIdentityProvider(
                new AlbOidcIdentityProvider.Expectations(arn, issuer, ALB_CLIENT),
                keysForRegion.apply(matcher.group(1)),
                Clock.systemUTC());
    }

    private static IllegalStateException missing(String variable) {
        return new IllegalStateException("Con " + ALB_OIDC + " debes definir " + variable);
    }
}
