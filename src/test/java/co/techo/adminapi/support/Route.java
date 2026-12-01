package co.techo.adminapi.support;

import java.util.List;

public record Route(String method, String path, FakeUpstream upstream, String upstreamPath, String query,
        String body, int status) {

    private static final String ID = ApiTest.UNIT_ID;
    private static final String CHILD = ApiTest.OTHER_ID;
    private static final String BODY = "{\"name\":\"Casa Ñandú\",\"areaM2\":18.50}";

    public static List<Route> all() {
        FakeUpstream contracts = Doubles.CONTRACTS;
        FakeUpstream payments = Doubles.PAYMENTS;
        FakeUpstream maintenance = Doubles.MAINTENANCE;
        String assignment = "{\"technicianUserId\":\"tecnico.demo\"}";
        return List.of(
                list("/buildings", contracts, "/buildings", "ownerUserId=propietario.demo&campus=ASAB"),
                send("POST", "/buildings", contracts, 201),
                read("/buildings/" + ID, contracts),
                send("PUT", "/buildings/" + ID, contracts, 200),
                list("/units", contracts, "/units",
                        "buildingId=" + ID + "&ownerUserId=propietario.demo&status=LEASED&type=ROOM&campus=BOSA"),
                send("POST", "/units", contracts, 201),
                read("/units/" + ID, contracts),
                send("PUT", "/units/" + ID, contracts, 200),
                send("PUT", "/units/" + ID + "/status", contracts, 200),
                send("POST", "/units/" + ID + "/photos/upload-url", contracts, 200),
                send("POST", "/units/" + ID + "/photos", contracts, 201),
                bodyless("DELETE", "/units/" + ID + "/photos/" + CHILD, contracts, 204),
                list("/leases", contracts, "/leases",
                        "tenantUserId=inquilino.demo&ownerUserId=propietario.demo&unitId=" + ID + "&status=ACTIVE"),
                send("POST", "/leases", contracts, 201),
                read("/leases/" + ID, contracts),
                bodyless("POST", "/leases/" + ID + "/activation", contracts, 200),
                send("POST", "/leases/" + ID + "/termination", contracts, 200),
                send("POST", "/leases/" + ID + "/rent-increases", contracts, 201),
                send("POST", "/leases/" + ID + "/documents/upload-url", contracts, 200),
                send("POST", "/leases/" + ID + "/documents", contracts, 201),
                read("/leases/" + ID + "/documents/" + CHILD + "/download-url", contracts),
                read("/ipc-rates", contracts),
                send("PUT", "/ipc-rates/2026", contracts, 200),
                read("/late-fee-rates", payments),
                send("PUT", "/late-fee-rates/2026-12-01", payments, 200),
                list("/invoices", payments, "/invoices",
                        "tenantUserId=inquilino.demo&ownerUserId=propietario.demo&leaseId=" + ID
                                + "&status=OVERDUE&period=2026-12&dueWithinDays=5"),
                read("/invoices/" + ID, payments),
                send("POST", "/invoices/generation", payments, 200),
                send("POST", "/invoices/overdue-evaluation", payments, 200),
                list("/maintenance-requests", maintenance, "/requests",
                        "tenantUserId=inquilino.demo&ownerUserId=propietario.demo&technicianUserId=tecnico.demo&unitId="
                                + ID + "&status=OPEN"),
                new Route("GET", "/maintenance-requests/" + ID, maintenance, "/requests/" + ID, null, null, 200),
                new Route("POST", "/maintenance-requests/" + ID + "/assignment", maintenance,
                        "/requests/" + ID + "/assignment", null, assignment, 200));
    }

    private static Route read(String path, FakeUpstream upstream) {
        return new Route("GET", path, upstream, path, null, null, 200);
    }

    private static Route list(String path, FakeUpstream upstream, String upstreamPath, String filters) {
        return new Route("GET", path, upstream, upstreamPath, filters + "&page=2&size=5", null, 200);
    }

    private static Route send(String method, String path, FakeUpstream upstream, int status) {
        return new Route(method, path, upstream, path, null, BODY, status);
    }

    private static Route bodyless(String method, String path, FakeUpstream upstream, int status) {
        return new Route(method, path, upstream, path, null, null, status);
    }

    @Override
    public String toString() {
        return method + " " + path;
    }
}
