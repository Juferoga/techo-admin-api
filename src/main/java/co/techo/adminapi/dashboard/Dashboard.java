package co.techo.adminapi.dashboard;

public record Dashboard(Units units, Overdue overdue, Maintenance maintenance) {

    public record Units(long total, long available, long leased, long underRepair) {
    }

    public record Overdue(long count, long amount) {
    }

    public record Maintenance(long open, long assigned, long inProgress) {
    }
}
