package com.campusflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class SavedEventTest extends IntegrationTest {

    @Test
    void savingAndUnsavingCanBeRepeatedSafely() {
        long id = event(organizer("Club"), "Talk", "PUBLISHED", TOMORROW, 5);
        String asha = studentToken(student("Asha"));
        String ravi = studentToken(student("Ravi"));
        String save = "/api/events/" + id + "/save";

        call(HttpMethod.PUT, save, asha).expectStatus().isNoContent();
        call(HttpMethod.PUT, save, asha).expectStatus().isNoContent();
        get("/api/me/saved-events", asha).expectBody()
                .jsonPath("$.length()").isEqualTo(1).jsonPath("$[0].title").isEqualTo("Talk");
        get("/api/me/saved-events", ravi).expectBody().json("[]");

        call(HttpMethod.DELETE, save, ravi).expectStatus().isNoContent();
        get("/api/me/saved-events", asha).expectBody().jsonPath("$.length()").isEqualTo(1);

        call(HttpMethod.DELETE, save, asha).expectStatus().isNoContent();
        call(HttpMethod.DELETE, save, asha).expectStatus().isNoContent();
        get("/api/me/saved-events", asha).expectBody().json("[]");
    }

    @Test
    void savedEventsComeNewestFirstAndStayAfterClosing() {
        long club = organizer("Club");
        long first = event(club, "First", "PUBLISHED", TOMORROW, 5);
        long second = event(club, "Second", "PUBLISHED", TOMORROW, 5);
        long third = event(club, "Third", "PUBLISHED", TOMORROW, 5);
        String asha = studentToken(student("Asha"));
        // Saved in an order that matches neither the ids nor their reverse.
        for (long id : new long[] {second, third, first}) {
            call(HttpMethod.PUT, "/api/events/" + id + "/save", asha).expectStatus().isNoContent();
        }
        db.sql("UPDATE events SET status = 'CLOSED' WHERE id = :id").param("id", second).update();

        get("/api/me/saved-events", asha).expectBody()
                .jsonPath("$.length()").isEqualTo(3)
                .jsonPath("$[0].title").isEqualTo("First")
                .jsonPath("$[1].title").isEqualTo("Third")
                .jsonPath("$[2].title").isEqualTo("Second");
    }

    @Test
    void missingEventCannotBeSaved() {
        expectError(call(HttpMethod.PUT, "/api/events/999/save", studentToken(student("Asha"))),
                404, "EVENT_NOT_FOUND");
    }
}
