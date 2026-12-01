package co.techo.adminapi.identity;

import co.techo.adminapi.upstream.UpstreamException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jboss.logging.Logger;

public final class HttpAlbPublicKeys implements AlbPublicKeys {

    private static final Logger LOG = Logger.getLogger(HttpAlbPublicKeys.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final int MAX_CACHED_KEYS = 32;

    private final URI baseUri;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final Map<String, ECPublicKey> cache = new ConcurrentHashMap<>();

    public HttpAlbPublicKeys(URI baseUri) {
        this.baseUri = baseUri;
    }

    public static URI regionalEndpoint(String region) {
        return URI.create("https://public-keys.auth.elb." + region + ".amazonaws.com/");
    }

    @Override
    public Optional<ECPublicKey> find(String keyId) {
        ECPublicKey cached = cache.get(keyId);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<ECPublicKey> fetched = fetch(keyId);
        fetched.ifPresent(key -> remember(keyId, key));
        return fetched;
    }

    private void remember(String keyId, ECPublicKey key) {
        if (cache.size() >= MAX_CACHED_KEYS) {
            cache.clear();
        }
        cache.put(keyId, key);
    }

    private Optional<ECPublicKey> fetch(String keyId) {
        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(keyId)).timeout(TIMEOUT).GET().build();
        HttpResponse<String> response = send(request);
        if (response.statusCode() == 403 || response.statusCode() == 404) {
            return Optional.empty();
        }
        if (response.statusCode() != 200) {
            LOG.warnf("El servicio de llaves del balanceador respondió %d", response.statusCode());
            throw UpstreamException.unavailable();
        }
        return Optional.of(parse(response.body()));
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.US_ASCII));
        } catch (IOException failure) {
            LOG.warn("No se pudo consultar la llave del balanceador", failure);
            throw UpstreamException.unavailable();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw UpstreamException.unavailable();
        }
    }

    private static ECPublicKey parse(String pem) {
        try {
            String encoded = pem.replaceAll("-----(BEGIN|END) PUBLIC KEY-----", "");
            byte[] der = Base64.getMimeDecoder().decode(encoded);
            return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            LOG.warn("La llave del balanceador no es una llave pública EC válida", invalid);
            throw UpstreamException.badGateway();
        }
    }
}
