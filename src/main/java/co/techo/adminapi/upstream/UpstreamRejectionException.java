package co.techo.adminapi.upstream;

import co.techo.adminapi.web.HttpStatusTitles;
import co.techo.commons.error.DomainException;
import co.techo.commons.error.FieldError;
import java.util.List;

public final class UpstreamRejectionException extends DomainException {

    private static final long serialVersionUID = 1L;

    UpstreamRejectionException(int status, String code, String detail, List<FieldError> errors) {
        super(status, HttpStatusTitles.of(status), code, detail, errors);
    }
}
