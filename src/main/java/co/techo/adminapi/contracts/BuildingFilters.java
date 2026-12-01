package co.techo.adminapi.contracts;

import co.techo.adminapi.upstream.PageFilters;
import jakarta.ws.rs.QueryParam;

public class BuildingFilters extends PageFilters {

    @QueryParam("ownerUserId")
    public String ownerUserId;

    @QueryParam("campus")
    public String campus;
}
