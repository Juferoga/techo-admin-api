package co.techo.adminapi.web;

import co.techo.commons.error.FieldError;
import co.techo.commons.error.ValidationException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class JsonBody {

    private static final byte[] EMPTY_OBJECT = "{}".getBytes(StandardCharsets.US_ASCII);
    private static final ObjectReader JSON =
            new ObjectMapper().reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private JsonBody() {
    }

    public static byte[] required(byte[] body) {
        if (body == null || !isObject(body)) {
            throw new ValidationException(List.of(new FieldError("body", "Envía un objeto JSON válido.")));
        }
        return body;
    }

    public static byte[] optional(byte[] body) {
        return body == null || body.length == 0 ? EMPTY_OBJECT.clone() : required(body);
    }

    private static boolean isObject(byte[] body) {
        try {
            JsonNode node = JSON.readTree(body);
            return node != null && node.isObject();
        } catch (IOException invalid) {
            return false;
        }
    }
}
