package co.techo.adminapi.support;

import co.techo.adminapi.support.FakeUpstream.Reply;

public final class Directory {

    public static final String TECHNICIANS = """
            {"data":{"users":[
              {"id":"tecnico.demo","email":"tecnico.demo@techo.test","displayName":"Tomas Supuesto",
               "groups":[{"displayName":"tecnicos"}]}
            ]}}""";

    private Directory() {
    }

    public static void withTechnician() {
        signsIn();
        Doubles.LLDAP.reply("POST", "/api/graphql", Reply.ok(TECHNICIANS));
    }

    public static void signsIn() {
        Doubles.LLDAP.reply("POST", "/auth/simple/login", Reply.ok("{\"token\":\"token-de-juguete\"}"));
    }
}
