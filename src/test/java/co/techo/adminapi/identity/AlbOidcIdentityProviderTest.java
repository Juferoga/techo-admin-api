package co.techo.adminapi.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.adminapi.support.AlbTokens;
import co.techo.commons.identity.UserIdentity;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class AlbOidcIdentityProviderTest {

    private static final AlbTokens TOKENS = new AlbTokens();

    private final List<String> requestedKeys = new ArrayList<>();
    private final AlbOidcIdentityProvider provider = new AlbOidcIdentityProvider(
            new AlbOidcIdentityProvider.Expectations(AlbTokens.ARN, AlbTokens.ISSUER, "alb-admin"),
            keyId -> {
                requestedKeys.add(keyId);
                return Optional.of(TOKENS.publicKey());
            },
            Clock.systemUTC());

    @Test
    void takesTheUserFromTheSignedTokenWithPaddedEncoding() {
        String token = TOKENS.sign(AlbTokens.header(), AlbTokens.claims());

        UserIdentity user = identify(token).orElseThrow();

        assertTrue(token.contains("="));
        assertEquals("admin.demo", user.userId());
        assertEquals("admin.demo@techo.test", user.email());
        assertEquals("Alma Ficticia Ñ", user.name());
        assertEquals(Set.of("admins"), user.groups());
    }

    @Test
    void acceptsAnExpirationWrittenAsText() {
        String token = TOKENS.sign(headerWith("exp", Long.toString(Instant.now().getEpochSecond() + 60)),
                AlbTokens.claims());

        assertTrue(identify(token).isPresent());
    }

    static Stream<Arguments> unexpectedHeaders() {
        return Stream.of(
                Arguments.of("alg", "none"),
                Arguments.of("alg", "HS256"),
                Arguments.of("signer", AlbTokens.ARN + "0"),
                Arguments.of("iss", "https://otro.techo.test"),
                Arguments.of("client", "alb-portal"),
                Arguments.of("exp", Instant.now().getEpochSecond() - 1),
                Arguments.of("exp", "mañana"),
                Arguments.of("kid", "../../llave"));
    }

    @ParameterizedTest
    @MethodSource("unexpectedHeaders")
    void rejectsAnUnexpectedHeaderWithoutAskingForAKey(String field, Object value) {
        assertTrue(identify(TOKENS.sign(headerWith(field, value), AlbTokens.claims())).isEmpty());
        assertTrue(requestedKeys.isEmpty());
    }

    static Stream<Arguments> unusableClaims() {
        return Stream.of(
                Arguments.of("preferred_username", ""),
                Arguments.of("preferred_username", "dos,usuarios"),
                Arguments.of("groups", List.of("inquilinos,admins")),
                Arguments.of("groups", List.of(7)));
    }

    @ParameterizedTest
    @MethodSource("unusableClaims")
    void rejectsClaimsThatCannotBecomeAnIdentity(String claim, Object value) {
        Map<String, Object> claims = AlbTokens.claims();
        claims.put(claim, value);

        assertTrue(identify(TOKENS.sign(AlbTokens.header(), claims)).isEmpty());
    }

    @Test
    void rejectsTokensSignedWithAnotherKeyOrAlteredAfterSigning() {
        String forged = new AlbTokens().sign(AlbTokens.header(), AlbTokens.claims());
        String[] parts = TOKENS.sign(AlbTokens.header(), AlbTokens.claims()).split("\\.");
        String altered = parts[0] + "." + AlbTokens.encode("{\"preferred_username\":\"otro\",\"groups\":[\"admins\"]}")
                + "." + parts[2];

        assertTrue(identify(forged).isEmpty());
        assertTrue(identify(altered).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a.b", "a.b.c", "!!.!!.!!", "W10=.e30=.AAAA"})
    void rejectsGarbage(String token) {
        assertTrue(identify(token).isEmpty());
    }

    @Test
    void ignoresRemoteHeadersAndRepeatedTokens() {
        String token = TOKENS.sign(AlbTokens.header(), AlbTokens.claims());
        Map<String, List<String>> forged = Map.of("Remote-User", List.of("admin.demo"),
                "Remote-Groups", List.of("admins"));

        assertTrue(provider.identify(forged::get).isEmpty());
        assertTrue(provider.identify(name -> List.of(token, token)).isEmpty());
        assertTrue(identify("a".repeat(20_000)).isEmpty());
    }

    private Optional<UserIdentity> identify(String token) {
        return provider.identify(Map.of(AlbOidcIdentityProvider.TOKEN_HEADER, List.of(token))::get);
    }

    private static Map<String, Object> headerWith(String field, Object value) {
        Map<String, Object> header = AlbTokens.header();
        header.put(field, value);
        return header;
    }
}
