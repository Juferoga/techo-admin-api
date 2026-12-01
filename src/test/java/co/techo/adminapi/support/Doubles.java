package co.techo.adminapi.support;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Doubles implements QuarkusTestResourceLifecycleManager {

    public static final FakeUpstream CONTRACTS = new FakeUpstream();
    public static final FakeUpstream PAYMENTS = new FakeUpstream();
    public static final FakeUpstream MAINTENANCE = new FakeUpstream();
    public static final FakeUpstream LLDAP = new FakeUpstream();

    public static List<FakeUpstream> all() {
        return List.of(CONTRACTS, PAYMENTS, MAINTENANCE, LLDAP);
    }

    @Override
    public Map<String, String> start() {
        Map<String, String> config = new HashMap<>();
        config.put("CONTRACTS_URL", CONTRACTS.url().toString());
        config.put("PAYMENTS_URL", PAYMENTS.url().toString());
        config.put("MAINTENANCE_URL", MAINTENANCE.url().toString());
        config.put("LDAP_GRAPHQL_URL", LLDAP.url().toString());
        config.put("LDAP_ADMIN_USER", "admin");
        config.put("LDAP_ADMIN_PASSWORD", "toy-password");
        config.put("IDENTITY_PROVIDER", "gateway-headers");
        config.put("APP_ENV", "local");
        config.put("quarkus.http.test-port", "0");
        config.put("quarkus.log.level", "ERROR");
        config.put("quarkus.log.category.\"techo.access\".level", "INFO");
        config.put("Timeout/value", "600");
        config.put("Timeout/unit", "MILLIS");
        config.put("Retry/delay", "5");
        config.put("Retry/jitter", "0");
        config.put("CircuitBreaker/delay", "60000");
        return config;
    }

    @Override
    public void stop() {
        all().forEach(FakeUpstream::reset);
    }
}
