package co.techo.adminapi.support;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class AlbTokens {

    public static final String ARN =
            "arn:aws:elasticloadbalancing:us-east-1:123456789012:loadbalancer/app/techo/0123456789abcdef";
    public static final String ISSUER = "https://auth.techo.test";
    public static final String KEY_ID = "0a1b2c3d-1111-4222-8333-444455556666";

    private final KeyPair keys = generateKeys();

    public ECPublicKey publicKey() {
        return (ECPublicKey) keys.getPublic();
    }

    public static Map<String, Object> header() {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("typ", "JWT");
        header.put("alg", "ES256");
        header.put("kid", KEY_ID);
        header.put("signer", ARN);
        header.put("iss", ISSUER);
        header.put("client", "alb-admin");
        header.put("exp", Instant.now().plusSeconds(120).getEpochSecond());
        return header;
    }

    public static Map<String, Object> claims() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", "9f0c6a52-7d3a-4b8e-9f55-000000000001");
        claims.put("preferred_username", "admin.demo");
        claims.put("email", "admin.demo@techo.test");
        claims.put("name", "Alma Ficticia Ñ");
        claims.put("groups", List.of("admins"));
        return claims;
    }

    public String sign(Map<String, Object> header, Map<String, Object> claims) {
        String content = encode(json(header)) + "." + encode(json(claims));
        try {
            Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
            signature.initSign(keys.getPrivate());
            signature.update(content.getBytes(StandardCharsets.UTF_8));
            return content + "." + Base64.getUrlEncoder().encodeToString(signature.sign());
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }

    public static String encode(String text) {
        return Base64.getUrlEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String json(Object value) {
        return switch (value) {
            case Map<?, ?> map -> map.entrySet().stream()
                    .map(entry -> "\"" + entry.getKey() + "\":" + json(entry.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
            case List<?> list -> list.stream().map(AlbTokens::json).collect(Collectors.joining(",", "[", "]"));
            case Number number -> number.toString();
            default -> "\"" + value + "\"";
        };
    }

    private static KeyPair generateKeys() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            return generator.generateKeyPair();
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
