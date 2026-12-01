package co.techo.adminapi.config;

import io.smallrye.config.ConfigMapping;
import java.net.URI;
import java.util.Optional;

@ConfigMapping(prefix = "techo")
public interface TechoConfig {

    Optional<String> environment();

    Identity identity();

    Lldap lldap();

    Upstream upstream();

    interface Identity {

        String provider();

        Optional<String> albArn();

        Optional<String> oidcIssuer();
    }

    interface Lldap {

        URI url();

        String adminUser();

        String adminPassword();
    }

    interface Upstream {

        URI contractsUrl();

        URI paymentsUrl();

        URI maintenanceUrl();
    }
}
