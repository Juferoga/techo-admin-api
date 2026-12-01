package co.techo.adminapi.maintenance;

import co.techo.adminapi.upstream.PageFilters;
import jakarta.ws.rs.QueryParam;

public class RequestFilters extends PageFilters {

    @QueryParam("tenantUserId")
    public String tenantUserId;

    @QueryParam("ownerUserId")
    public String ownerUserId;

    @QueryParam("technicianUserId")
    public String technicianUserId;

    @QueryParam("unitId")
    public String unitId;

    @QueryParam("status")
    public String status;
}
