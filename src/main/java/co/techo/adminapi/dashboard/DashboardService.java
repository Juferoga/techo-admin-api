package co.techo.adminapi.dashboard;

import co.techo.adminapi.contracts.ContractsReads;
import co.techo.adminapi.contracts.UnitFilters;
import co.techo.adminapi.maintenance.MaintenanceReads;
import co.techo.adminapi.maintenance.RequestFilters;
import co.techo.adminapi.payments.InvoiceFilters;
import co.techo.adminapi.payments.PaymentsReads;
import co.techo.adminapi.upstream.PageFilters;
import co.techo.adminapi.upstream.UpstreamException;
import co.techo.adminapi.upstream.UpstreamResponses;
import co.techo.commons.paging.PageRequest;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
public class DashboardService {

    private static final int MAX_INVOICE_PAGES = 100;

    private final ContractsReads contracts;
    private final PaymentsReads payments;
    private final MaintenanceReads maintenance;
    private final UpstreamResponses upstream;

    DashboardService(@RestClient ContractsReads contracts, @RestClient PaymentsReads payments,
            @RestClient MaintenanceReads maintenance, UpstreamResponses upstream) {
        this.contracts = contracts;
        this.payments = payments;
        this.maintenance = maintenance;
        this.upstream = upstream;
    }

    public Dashboard summarize() {
        return new Dashboard(units(), overdue(), openMaintenance());
    }

    private Dashboard.Units units() {
        long available = unitsIn("AVAILABLE");
        long leased = unitsIn("LEASED");
        long underRepair = unitsIn("UNDER_REPAIR");
        return new Dashboard.Units(available + leased + underRepair, available, leased, underRepair);
    }

    private Dashboard.Maintenance openMaintenance() {
        return new Dashboard.Maintenance(requestsIn("OPEN"), requestsIn("ASSIGNED"), requestsIn("IN_PROGRESS"));
    }

    private long unitsIn(String status) {
        UnitFilters filters = firstItemOnly(new UnitFilters());
        filters.status = status;
        return upstream.read(contracts.listUnits(filters), Total.class).required();
    }

    private long requestsIn(String status) {
        RequestFilters filters = firstItemOnly(new RequestFilters());
        filters.status = status;
        return upstream.read(maintenance.listRequests(filters), Total.class).required();
    }

    private Dashboard.Overdue overdue() {
        long count = 0;
        long amount = 0;
        long seen = 0;
        for (int page = 0; page < MAX_INVOICE_PAGES; page++) {
            InvoicePage invoices = overduePage(page);
            if (page == 0) {
                count = invoices.total();
            }
            amount += invoices.pendingAmount();
            seen += invoices.items().size();
            if (invoices.items().isEmpty() || seen >= invoices.total()) {
                return new Dashboard.Overdue(count, amount);
            }
        }
        throw UpstreamException.badGateway();
    }

    private InvoicePage overduePage(int page) {
        InvoiceFilters filters = new InvoiceFilters();
        filters.status = "OVERDUE";
        filters.page = Integer.toString(page);
        filters.size = Integer.toString(PageRequest.MAX_SIZE);
        return upstream.read(payments.listInvoices(filters), InvoicePage.class);
    }

    private static <T extends PageFilters> T firstItemOnly(T filters) {
        filters.size = Integer.toString(PageRequest.MIN_SIZE);
        return filters;
    }

    record Total(Long total) {

        long required() {
            if (total == null) {
                throw UpstreamException.badGateway();
            }
            return total;
        }
    }

    record InvoicePage(List<Balance> items, Long total) {

        InvoicePage {
            if (items == null || total == null
                    || items.stream().anyMatch(item -> item == null || item.pendingAmount() == null)) {
                throw new IllegalArgumentException("La página de cuentas de cobro está incompleta");
            }
        }

        long pendingAmount() {
            return items.stream().mapToLong(Balance::pendingAmount).sum();
        }
    }

    record Balance(Long pendingAmount) {
    }
}
