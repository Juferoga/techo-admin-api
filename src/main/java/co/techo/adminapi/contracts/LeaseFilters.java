package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.PageFilters;
import jakarta.ws.rs.QueryParam;

public class LeaseFilters extends PageFilters {

    @QueryParam("tenantUserId")
    public String tenantUserId;

    @QueryParam("ownerUserId")
    public String ownerUserId;

    @QueryParam("unitId")
    public String unitId;

    @QueryParam("status")
    public String status;
}
