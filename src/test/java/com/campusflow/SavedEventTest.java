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
    void missingEventCannotBeSaved() {
        expectError(call(HttpMethod.PUT, "/api/events/999/save", studentToken(student("Asha"))),
                404, "EVENT_NOT_FOUND");
    }
}
