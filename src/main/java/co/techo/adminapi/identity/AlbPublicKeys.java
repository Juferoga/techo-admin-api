package co.techo.adminapi.identity;

import java.security.interfaces.ECPublicKey;
import java.util.Optional;

@FunctionalInterface
public interface AlbPublicKeys {

    Optional<ECPublicKey> find(String keyId);
}
