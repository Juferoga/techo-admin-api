package co.techo.adminapi.upstream;

import co.techo.adminapi.web.HttpStatusTitles;
import co.techo.commons.error.DomainException;
import java.util.List;

public final class UpstreamException extends DomainException {

    public static final String CODE = "UPSTREAM_ERROR";

    private static final long serialVersionUID = 1L;

    private UpstreamException(int status, String detail) {
        super(status, HttpStatusTitles.of(status), CODE, detail, List.of());
    }

    public static UpstreamException badGateway() {
        return new UpstreamException(502, "Un servicio del que depende la consola respondió con un error.");
    }

    public static UpstreamException unavailable() {
        return new UpstreamException(503, "Un servicio del que depende la consola no está disponible.");
    }
}
