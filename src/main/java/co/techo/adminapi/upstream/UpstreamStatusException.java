package co.techo.adminapi.upstream;

public class UpstreamStatusException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;

    public UpstreamStatusException(int status) {
        super("La dependencia respondió " + status);
        this.status = status;
    }

    public static UpstreamStatusException of(int status) {
        return switch (status) {
            case 502, 503, 504 -> new TransientUpstreamStatusException(status);
            default -> new UpstreamStatusException(status);
        };
    }

    public int status() {
        return status;
    }
}
