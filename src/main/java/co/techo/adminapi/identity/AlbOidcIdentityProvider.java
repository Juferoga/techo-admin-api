package co.techo.adminapi.identity;

import co.techo.commons.identity.UserIdentity;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.jboss.logging.Logger;

public final class AlbOidcIdentityProvider implements IdentityProvider {

    public static final String TOKEN_HEADER = "x-amzn-oidc-data";

    private static final Logger LOG = Logger.getLogger(AlbOidcIdentityProvider.class);
    private static final String ALGORITHM = "ES256";
    private static final String JCA_ALGORITHM = "SHA256withECDSAinP1363Format";
    private static final int SIGNATURE_BYTES = 64;
    private static final int P256_FIELD_BITS = 256;
    private static final int MAX_TOKEN_LENGTH = 16_384;
    private static final Pattern KEY_ID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern EPOCH_SECONDS = Pattern.compile("[0-9]{1,12}");
    private static final ObjectReader JSON =
            new ObjectMapper().reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private final Expectations expected;
    private final AlbPublicKeys publicKeys;
    private final Clock clock;

    public AlbOidcIdentityProvider(Expectations expected, AlbPublicKeys publicKeys, Clock clock) {
        this.expected = expected;
        this.publicKeys = publicKeys;
        this.clock = clock;
    }

    public record Expectations(String signer, String issuer, String client) {
    }

    @Override
    public Optional<UserIdentity> identify(Function<String, List<String>> headerValues) {
        List<String> values = headerValues.apply(TOKEN_HEADER);
        if (values == null || values.size() != 1) {
            return Optional.empty();
        }
        return verify(values.getFirst());
    }

    private Optional<UserIdentity> verify(String token) {
        if (token.length() > MAX_TOKEN_LENGTH) {
            return rejected("es demasiado largo");
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            return rejected("no tiene tres partes");
        }
        Optional<JsonNode> header = decodeObject(parts[0]);
        if (header.isEmpty() || !hasExpectedHeader(header.get())) {
            return rejected("tiene una cabecera no esperada");
        }
        Optional<ECPublicKey> key = publicKeys.find(header.get().path("kid").textValue())
                .filter(candidate -> candidate.getParams().getCurve().getField().getFieldSize() == P256_FIELD_BITS);
        if (key.isEmpty() || !hasValidSignature(parts, key.get())) {
            return rejected("no tiene una firma válida");
        }
        return decodeObject(parts[1]).flatMap(AlbOidcIdentityProvider::toIdentity);
    }

    private boolean hasExpectedHeader(JsonNode header) {
        return ALGORITHM.equals(header.path("alg").textValue())
                && expected.signer().equals(header.path("signer").textValue())
                && expected.issuer().equals(header.path("iss").textValue())
                && expected.client().equals(header.path("client").textValue())
                && isNotExpired(header.path("exp"))
                && KEY_ID.matcher(header.path("kid").asText("")).matches();
    }

    private boolean isNotExpired(JsonNode expiration) {
        long now = clock.instant().getEpochSecond();
        if (expiration.isNumber()) {
            return expiration.longValue() > now;
        }
        String text = expiration.asText("");
        return EPOCH_SECONDS.matcher(text).matches() && Long.parseLong(text) > now;
    }

    private static boolean hasValidSignature(String[] parts, ECPublicKey key) {
        try {
            byte[] signature = Base64.getUrlDecoder().decode(parts[2]);
            if (signature.length != SIGNATURE_BYTES) {
                return false;
            }
            Signature verifier = Signature.getInstance(JCA_ALGORITHM);
            verifier.initVerify(key);
            verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8));
            return verifier.verify(signature);
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            return false;
        }
    }

    private static Optional<JsonNode> decodeObject(String part) {
        try {
            JsonNode node = JSON.readTree(Base64.getUrlDecoder().decode(part));
            return Optional.ofNullable(node).filter(JsonNode::isObject);
        } catch (IOException | IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    private static Optional<UserIdentity> toIdentity(JsonNode claims) {
        String userId = claims.path("preferred_username").textValue();
        Set<String> groups = new HashSet<>();
        for (JsonNode group : claims.path("groups")) {
            String name = group.textValue();
            if (name == null || name.contains(",")) {
                return rejected("tiene grupos no válidos");
            }
            groups.add(name);
        }
        try {
            return Optional.of(new UserIdentity(
                    userId, claims.path("email").asText(""), claims.path("name").asText(""), groups));
        } catch (IllegalArgumentException invalid) {
            return rejected("tiene datos de usuario no válidos");
        }
    }

    private static Optional<UserIdentity> rejected(String reason) {
        LOG.warnf("Se rechazó el token del balanceador porque %s", reason);
        return Optional.empty();
    }
}
