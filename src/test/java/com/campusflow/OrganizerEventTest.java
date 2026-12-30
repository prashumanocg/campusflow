package com.campusflow;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class OrganizerEventTest extends IntegrationTest {

    private static final String EVENTS = "/api/organizer/events";

    private long club;
    private String organizer;

    @BeforeEach
    void users() {
        club = organizer("Club");
        organizer = organizerToken(club);
    }

    @Test
    void draftIsCreatedPublishedAndClosed() {
        Map<?, ?> created = call(HttpMethod.POST, EVENTS, organizer, eventBody("Git basics", 40))
                .expectStatus().isCreated().expectBody(Map.class).returnResult().getResponseBody();
        String path = EVENTS + "/" + created.get("id");

        get(path, organizer).expectStatus().isOk().expectBody()
                .jsonPath("$.status").isEqualTo("DRAFT")
                .jsonPath("$.category").isEqualTo("WORKSHOP")
                .jsonPath("$.startsAt").isEqualTo(TOMORROW.toString())
                .jsonPath("$.seatsLeft").isEqualTo(40);
        call(HttpMethod.POST, path + "/publish", organizer).expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("PUBLISHED");
        call(HttpMethod.POST, path + "/close-registrations", organizer).expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("CLOSED");
        get(EVENTS, organizer).expectBody().jsonPath("$.length()").isEqualTo(1);
    }

    @Test
    void statusOnlyMovesForward() {
        String draft = EVENTS + "/" + event(club, "Draft", "DRAFT", TOMORROW, 10);
        String published = EVENTS + "/" + event(club, "Published", "PUBLISHED", TOMORROW, 10);
        String closed = EVENTS + "/" + event(club, "Closed", "CLOSED", TOMORROW, 10);

        expectError(call(HttpMethod.POST, draft + "/close-registrations", organizer), 409, "INVALID_STATUS");
        expectError(call(HttpMethod.POST, published + "/publish", organizer), 409, "INVALID_STATUS");
        expectError(call(HttpMethod.POST, closed + "/publish", organizer), 409, "INVALID_STATUS");
        expectError(call(HttpMethod.POST, closed + "/close-registrations", organizer), 409, "INVALID_STATUS");
    }

    @Test
    void invalidEventNamesEachBadField() {
        Map<String, Object> body = eventBody(" ", 0);
        body.put("startsAt", YESTERDAY.toString());
        body.remove("venue");
        call(HttpMethod.POST, EVENTS, organizer, body).expectStatus().isBadRequest().expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
                .jsonPath("$.errors.title").exists()
                .jsonPath("$.errors.capacity").exists()
                .jsonPath("$.errors.startsAt").exists()
                .jsonPath("$.errors.venue").exists();
    }

    @Test
    void eventMustEndAfterItStarts() {
        Map<String, Object> body = eventBody("Backwards", 10);
        body.put("endsAt", TOMORROW.toString());
        call(HttpMethod.POST, EVENTS, organizer, body).expectStatus().isBadRequest().expectBody()
                .jsonPath("$.errors.timeRange").isEqualTo("endsAt must be after startsAt");
    }

    @Test
    void capacityAboveTheLimitIsRejected() {
        call(HttpMethod.POST, EVENTS, organizer, eventBody("Too big", 5001)).expectStatus().isBadRequest().expectBody()
                .jsonPath("$.errors.capacity").exists();
    }

    /** Java keeps nanoseconds, PostgreSQL only microseconds, so these two times are stored as the same one. */
    @Test
    void timesThatAreEqualOnceStoredAre400() {
        Map<String, Object> body = eventBody("Instant", 10);
        body.put("startsAt", TOMORROW.plusNanos(100).toString());
        body.put("endsAt", TOMORROW.plusNanos(200).toString());
        expectError(call(HttpMethod.POST, EVENTS, organizer, body), 400, "VALIDATION_FAILED");
        String existing = EVENTS + "/" + event(club, "Draft", "DRAFT", TOMORROW, 10);
        expectError(call(HttpMethod.PUT, existing, organizer, body), 400, "VALIDATION_FAILED");
    }

    @Test
    void numbersAreNotSilentlyConverted() {
        for (double capacity : new double[] {5000.9, 1.9}) {
            Map<String, Object> body = eventBody("Fraction", 10);
            body.put("capacity", capacity);
            expectError(call(HttpMethod.POST, EVENTS, organizer, body), 400, "BAD_REQUEST");
        }
        // Without this, Jackson reads a number as the position of an enum constant.
        for (Object category : new Object[] {1, "1"}) {
            Map<String, Object> body = eventBody("Ordinal", 10);
            body.put("category", category);
            expectError(call(HttpMethod.POST, EVENTS, organizer, body), 400, "BAD_REQUEST");
        }
    }

    @Test
    void unreadableOrUnstorableBodiesAre400() {
        Map<String, Object> badCategory = eventBody("Bad", 10);
        badCategory.put("category", "NOPE");
        expectError(call(HttpMethod.POST, EVENTS, organizer, badCategory), 400, "BAD_REQUEST");
        expectError(call(HttpMethod.POST, EVENTS, organizer, eventBody("a\u0000b", 10)), 400, "VALIDATION_FAILED");
    }

    @Test
    void publishedEventCanBeEditedButNotBelowItsRegistrations() {
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        register(id, studentToken(student("Asha"))).expectStatus().isCreated();
        register(id, studentToken(student("Ravi"))).expectStatus().isCreated();

        expectError(call(HttpMethod.PUT, EVENTS + "/" + id, organizer, eventBody("Talk", 1)),
                409, "CAPACITY_BELOW_REGISTERED");
        call(HttpMethod.PUT, EVENTS + "/" + id, organizer, eventBody("Renamed", 2)).expectStatus().isOk().expectBody()
                .jsonPath("$.title").isEqualTo("Renamed")
                .jsonPath("$.status").isEqualTo("PUBLISHED")
                .jsonPath("$.seatsLeft").isEqualTo(0);
    }

    @Test
    void startedEventsAreFrozenButAnOutdatedDraftCanBeFixed() {
        String started = EVENTS + "/" + event(club, "Started", "PUBLISHED", YESTERDAY, 10);
        expectError(call(HttpMethod.PUT, started, organizer, eventBody("Too late", 10)), 409, "EVENT_STARTED");
        String startedClosed = EVENTS + "/" + event(club, "Started and closed", "CLOSED", YESTERDAY, 10);
        expectError(call(HttpMethod.PUT, startedClosed, organizer, eventBody("Too late", 10)), 409, "EVENT_STARTED");

        String oldDraft = EVENTS + "/" + event(club, "Old draft", "DRAFT", YESTERDAY, 10);
        expectError(call(HttpMethod.POST, oldDraft + "/publish", organizer), 409, "EVENT_STARTED");
        call(HttpMethod.PUT, oldDraft, organizer, eventBody("Moved", 10)).expectStatus().isOk();
        call(HttpMethod.POST, oldDraft + "/publish", organizer).expectStatus().isOk();
    }
}
