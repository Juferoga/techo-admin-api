package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.PageFilters;
import jakarta.ws.rs.QueryParam;

public class UnitFilters extends PageFilters {

    @QueryParam("buildingId")
    public String buildingId;

    @QueryParam("ownerUserId")
    public String ownerUserId;

    @QueryParam("status")
    public String status;

    @QueryParam("type")
    public String type;

    @QueryParam("campus")
    public String campus;
}
