package com.campusflow;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

class AccessControlTest extends IntegrationTest {

    private record Endpoint(HttpMethod method, String path) {
    }

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    /** Read from Spring rather than typed out. A new secured endpoint fails the hasSize counts until they are updated. */
    private List<Endpoint> endpoints() {
        return mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream()
                        .filter(path -> path.startsWith("/api/"))
                        .flatMap(path -> info.getMethodsCondition().getMethods().stream()
                                .map(method -> new Endpoint(method.asHttpMethod(), path.replace("{id}", "1")))))
                .toList();
    }

    @Test
    void everyEndpointExceptAuthNeedsAToken() {
        List<Endpoint> secured = endpoints().stream().filter(e -> !e.path().startsWith("/api/auth/")).toList();
        assertThat(secured).hasSize(16);
        for (Endpoint endpoint : secured) {
            expectError(call(endpoint.method(), endpoint.path(), null), 401, "UNAUTHENTICATED");
        }
    }

    @Test
    void studentsCannotUseAnyOrganizerEndpoint() {
        String student = studentToken(student("Asha"));
        List<Endpoint> organizerOnly = endpoints().stream()
                .filter(e -> e.path().startsWith("/api/organizer/")).toList();
        assertThat(organizerOnly).hasSize(8);
        for (Endpoint endpoint : organizerOnly) {
            expectError(call(endpoint.method(), endpoint.path(), student), 403, "FORBIDDEN");
        }
    }

    @Test
    void organizersCannotUseAnyStudentEndpoint() {
        String organizer = organizerToken(organizer("Club"));
        List<Endpoint> studentOnly = endpoints().stream()
                .filter(e -> e.path().startsWith("/api/me/") || e.path().endsWith("/save")
                        || e.path().endsWith("/registration")).toList();
        assertThat(studentOnly).hasSize(6);
        for (Endpoint endpoint : studentOnly) {
            expectError(call(endpoint.method(), endpoint.path(), organizer), 403, "FORBIDDEN");
        }
    }

    @Test
    void organizersCannotTouchEachOthersEvents() {
        long owner = organizer("Owner");
        String intruder = organizerToken(organizer("Intruder"));
        for (String status : List.of("DRAFT", "PUBLISHED")) {
            String path = "/api/organizer/events/" + event(owner, "Private", status, TOMORROW, 10);
            expectError(get(path, intruder), 404, "EVENT_NOT_FOUND");
            expectError(call(HttpMethod.PUT, path, intruder, eventBody("Hijacked", 5)), 404, "EVENT_NOT_FOUND");
            expectError(call(HttpMethod.POST, path + "/publish", intruder), 404, "EVENT_NOT_FOUND");
            expectError(call(HttpMethod.POST, path + "/close-registrations", intruder), 404, "EVENT_NOT_FOUND");
            expectError(get(path + "/registrants", intruder), 404, "EVENT_NOT_FOUND");
            expectError(get(path + "/registrants/export", intruder), 404, "EVENT_NOT_FOUND");
        }
        get("/api/organizer/events", intruder).expectStatus().isOk().expectBody().json("[]");

        List<Map<String, Object>> rows = db.sql("SELECT title, status FROM events ORDER BY id").query().listOfRows();
        assertThat(rows).containsExactly(
                Map.of("title", "Private", "status", "DRAFT"), Map.of("title", "Private", "status", "PUBLISHED"));
    }

    @Test
    void swaggerIsPublic() {
        get("/v3/api-docs", null).expectStatus().isOk().expectBody()
                .jsonPath("$.info.title").isEqualTo("CampusFlow API")
                .jsonPath("$.components.securitySchemes.bearer.scheme").isEqualTo("bearer");
        get("/swagger-ui/index.html", null).expectStatus().isOk();
    }
}
