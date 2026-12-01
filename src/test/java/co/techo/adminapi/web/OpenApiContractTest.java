package co.techo.adminapi.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import co.techo.adminapi.contracts.BuildingsResource;
import co.techo.adminapi.contracts.IpcRatesResource;
import co.techo.adminapi.contracts.LeasesResource;
import co.techo.adminapi.contracts.UnitsResource;
import co.techo.adminapi.dashboard.DashboardResource;
import co.techo.adminapi.maintenance.MaintenanceRequestsResource;
import co.techo.adminapi.payments.InvoicesResource;
import co.techo.adminapi.payments.LateFeeRatesResource;
import co.techo.adminapi.session.SessionResource;
import co.techo.adminapi.users.UsersResource;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.HttpMethod;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class OpenApiContractTest {

    private static final List<Class<?>> RESOURCES = List.of(HealthResource.class, SessionResource.class,
            DashboardResource.class, UsersResource.class, BuildingsResource.class, UnitsResource.class,
            LeasesResource.class, IpcRatesResource.class, InvoicesResource.class, LateFeeRatesResource.class,
            MaintenanceRequestsResource.class);
    private static final Set<String> METHODS = Set.of("get", "post", "put", "delete");

    @Test
    void documentsExactlyTheRoutesAndQueryParametersThatExist() throws IOException {
        Map<String, Set<String>> implemented = implementedOperations();
        implemented.put("GET /metrics", Set.of());

        assertEquals(implemented, documentedOperations());
    }

    private static Map<String, Set<String>> implementedOperations() {
        Map<String, Set<String>> operations = new TreeMap<>();
        for (Class<?> resource : RESOURCES) {
            String root = resource.getAnnotation(Path.class).value();
            for (Method method : resource.getDeclaredMethods()) {
                verbOf(method).ifPresent(verb -> {
                    Path child = method.getAnnotation(Path.class);
                    operations.put(verb + " " + root + (child == null ? "" : child.value()), queryParameters(method));
                });
            }
        }
        return operations;
    }

    private static Optional<String> verbOf(Method method) {
        for (Annotation annotation : method.getAnnotations()) {
            HttpMethod verb = annotation.annotationType().getAnnotation(HttpMethod.class);
            if (verb != null) {
                return Optional.of(verb.value());
            }
        }
        return Optional.empty();
    }

    private static Set<String> queryParameters(Method method) {
        Set<String> names = new TreeSet<>();
        for (Parameter parameter : method.getParameters()) {
            if (parameter.isAnnotationPresent(QueryParam.class)) {
                names.add(parameter.getAnnotation(QueryParam.class).value());
            }
            if (parameter.isAnnotationPresent(BeanParam.class)) {
                for (Field field : parameter.getType().getFields()) {
                    names.add(field.getAnnotation(QueryParam.class).value());
                }
            }
        }
        return names;
    }

    private static Map<String, Set<String>> documentedOperations() throws IOException {
        JsonNode document = new ObjectMapper(new YAMLFactory())
                .readTree(java.nio.file.Path.of("openapi", "openapi.yaml").toFile());
        Map<String, Set<String>> operations = new TreeMap<>();
        document.path("paths").properties().forEach(path -> path.getValue().properties().stream()
                .filter(entry -> METHODS.contains(entry.getKey()))
                .forEach(entry -> {
                    Set<String> names = new TreeSet<>();
                    for (JsonNode parameter : entry.getValue().path("parameters")) {
                        JsonNode resolved = resolve(document, parameter);
                        if ("query".equals(resolved.path("in").asText())) {
                            names.add(resolved.path("name").asText());
                        }
                    }
                    operations.put(entry.getKey().toUpperCase(Locale.ROOT) + " " + path.getKey(), names);
                }));
        return operations;
    }

    private static JsonNode resolve(JsonNode document, JsonNode parameter) {
        String reference = parameter.path("$ref").asText("");
        return reference.isEmpty() ? parameter : document.at(reference.substring(1));
    }
}
