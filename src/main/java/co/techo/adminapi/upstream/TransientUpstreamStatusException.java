package co.techo.adminapi.upstream;

public final class TransientUpstreamStatusException extends UpstreamStatusException {

    private static final long serialVersionUID = 1L;

    public TransientUpstreamStatusException(int status) {
        super(status);
    }
}
