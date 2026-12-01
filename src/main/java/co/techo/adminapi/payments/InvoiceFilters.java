package co.techo.adminapi.payments;

import co.techo.adminapi.upstream.PageFilters;
import jakarta.ws.rs.QueryParam;

public class InvoiceFilters extends PageFilters {

    @QueryParam("tenantUserId")
    public String tenantUserId;

    @QueryParam("ownerUserId")
    public String ownerUserId;

    @QueryParam("leaseId")
    public String leaseId;

    @QueryParam("status")
    public String status;

    @QueryParam("period")
    public String period;

    @QueryParam("dueWithinDays")
    public String dueWithinDays;
}
