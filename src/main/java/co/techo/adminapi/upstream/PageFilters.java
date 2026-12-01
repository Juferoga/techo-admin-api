package co.techo.adminapi.upstream;

import jakarta.ws.rs.QueryParam;

public abstract class PageFilters {

    @QueryParam("page")
    public String page;

    @QueryParam("size")
    public String size;
}
