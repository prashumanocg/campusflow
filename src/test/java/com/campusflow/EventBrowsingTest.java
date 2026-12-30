package com.campusflow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;

class EventBrowsingTest extends IntegrationTest {

    private long club;
    private String student;

    @BeforeEach
    void users() {
        club = organizer("Club");
        student = studentToken(student("Asha"));
    }

    @Test
    void listShowsUpcomingPublishedAndClosedEventsSoonestFirst() {
        event(club, "Later", "PUBLISHED", TOMORROW.plusSeconds(3600), 10);
        event(club, "Sooner", "CLOSED", TOMORROW, 10);
        event(club, "Hidden draft", "DRAFT", TOMORROW, 10);
        event(club, "Already over", "PUBLISHED", YESTERDAY, 10);

        get("/api/events", student).expectStatus().isOk().expectBody()
                .jsonPath("$.content.length()").isEqualTo(2)
                .jsonPath("$.content[0].title").isEqualTo("Sooner")
                .jsonPath("$.content[1].title").isEqualTo("Later")
                .jsonPath("$.content[1].seatsLeft").isEqualTo(10)
                .jsonPath("$.content[1].organizerName").isEqualTo("Club")
                .jsonPath("$.page.totalElements").isEqualTo(2);
    }

    @Test
    void searchIgnoresCaseAndLooksAtTitleDescriptionAndVenue() {
        event(club, "Hackathon", "PUBLISHED", TOMORROW, 10);
        event(club, "Music night", "PUBLISHED", TOMORROW, 10);

        get("/api/events?q=HACK", student).expectBody().jsonPath("$.content.length()").isEqualTo(1)
                .jsonPath("$.content[0].title").isEqualTo("Hackathon");
        get("/api/events?q=anna%20audi", student).expectBody().jsonPath("$.content.length()").isEqualTo(2);
        get("/api/events?q=a%20description", student).expectBody().jsonPath("$.content.length()").isEqualTo(2);
        get("/api/events?q=chess", student).expectBody().jsonPath("$.content.length()").isEqualTo(0);
    }

    @Test
    void searchTreatsWildcardsAsPlainText() {
        event(club, "100% Java!", "PUBLISHED", TOMORROW, 10);
        event(club, "Robotics", "PUBLISHED", TOMORROW, 10);

        get("/api/events?q=%25", student).expectBody()
                .jsonPath("$.content.length()").isEqualTo(1).jsonPath("$.content[0].title").isEqualTo("100% Java!");
        get("/api/events?q=java!", student).expectBody().jsonPath("$.content.length()").isEqualTo(1);
        get("/api/events?q=_", student).expectBody().jsonPath("$.content.length()").isEqualTo(0);
    }

    @Test
    void categoryAndPagingNarrowTheList() {
        for (int i = 0; i < 3; i++) {
            event(club, "Tech " + i, "PUBLISHED", TOMORROW.plusSeconds(i), 10);
        }
        get("/api/events?category=SPORTS", student).expectBody().jsonPath("$.content.length()").isEqualTo(0);
        get("/api/events?category=TECHNICAL&page=1&size=2", student).expectBody()
                .jsonPath("$.content.length()").isEqualTo(1)
                .jsonPath("$.content[0].title").isEqualTo("Tech 2")
                .jsonPath("$.page.totalPages").isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"size=0", "size=101", "page=-1", "page=2147483647"})
    void badPagingIsAValidationError(String query) {
        expectError(get("/api/events?" + query, student), 400, "VALIDATION_FAILED");
    }

    @Test
    void otherBadParametersAreAlso400() {
        expectError(get("/api/events?category=NOPE", student), 400, "BAD_REQUEST");
        expectError(get("/api/events/abc", student), 400, "BAD_REQUEST");
        expectError(get("/api/events?q=%00", student), 400, "VALIDATION_FAILED");
        // Not UTF-8. Tomcat refuses it before the controller runs.
        expectError(get("/api/events?q=%FF", student), 400, "VALIDATION_FAILED");
    }

    @Test
    void draftsAreInvisibleEverywhereEvenToTheirOwner() {
        String draft = "/api/events/" + event(club, "Secret", "DRAFT", TOMORROW, 10);
        expectError(get(draft, student), 404, "EVENT_NOT_FOUND");
        expectError(get(draft, organizerToken(club)), 404, "EVENT_NOT_FOUND");
        expectError(call(HttpMethod.PUT, draft + "/save", student), 404, "EVENT_NOT_FOUND");
        expectError(call(HttpMethod.POST, draft + "/registration", student), 404, "EVENT_NOT_FOUND");
        get("/api/events?q=secret", student).expectBody().jsonPath("$.content.length()").isEqualTo(0);
    }

    @Test
    void pastEventsCanStillBeOpenedById() {
        long past = event(club, "Already over", "PUBLISHED", YESTERDAY, 10);
        get("/api/events/" + past, student).expectStatus().isOk()
                .expectBody().jsonPath("$.title").isEqualTo("Already over");
    }

    @Test
    void unknownPathsAndMethodsUseTheSameErrorFormat() {
        expectError(get("/api/nothing-here", student), 404, "NOT_FOUND");
        expectError(call(HttpMethod.DELETE, "/api/events", student), 405, "METHOD_NOT_ALLOWED");
    }
}
