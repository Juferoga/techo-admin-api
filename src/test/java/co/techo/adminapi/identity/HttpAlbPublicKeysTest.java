package co.techo.adminapi.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.AlbTokens;
import co.techo.adminapi.support.FakeUpstream;
import co.techo.adminapi.support.FakeUpstream.Reply;
import co.techo.adminapi.upstream.UpstreamException;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HttpAlbPublicKeysTest {

    private final FakeUpstream endpoint = new FakeUpstream();
    private final HttpAlbPublicKeys keys = new HttpAlbPublicKeys(endpoint.url().resolve("/"));
    private final AlbTokens tokens = new AlbTokens();

    @AfterEach
    void stop() {
        endpoint.stop();
    }

    @Test
    void downloadsEachKeyOnce() {
        String pem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(tokens.publicKey().getEncoded())
                + "\n-----END PUBLIC KEY-----\n";
        endpoint.reply("GET", "/" + AlbTokens.KEY_ID, new Reply(200, "text/plain", pem, 0));

        assertEquals(tokens.publicKey(), keys.find(AlbTokens.KEY_ID).orElseThrow());
        assertEquals(tokens.publicKey(), keys.find(AlbTokens.KEY_ID).orElseThrow());

        assertEquals(1, endpoint.received().size());
    }

    @Test
    void knowsNothingAboutAMissingKey() {
        assertTrue(keys.find(AlbTokens.KEY_ID).isEmpty());
    }

    @Test
    void separatesAnUnavailableEndpointFromABrokenKey() {
        endpoint.reply("GET", "/" + AlbTokens.KEY_ID, Reply.empty(500));
        assertEquals(503, assertThrows(UpstreamException.class, () -> keys.find(AlbTokens.KEY_ID)).status());

        endpoint.reply("GET", "/" + AlbTokens.KEY_ID, Reply.ok("esto no es una llave"));
        assertEquals(502, assertThrows(UpstreamException.class, () -> keys.find(AlbTokens.KEY_ID)).status());

        endpoint.stop();
        assertEquals(503, assertThrows(UpstreamException.class, () -> keys.find(AlbTokens.KEY_ID)).status());
    }

    @Test
    void usesTheRegionalAwsEndpoint() {
        assertEquals("https://public-keys.auth.elb.us-east-1.amazonaws.com/",
                HttpAlbPublicKeys.regionalEndpoint("us-east-1").toString());
    }
}
