package com.campusflow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegistrationTest extends IntegrationTest {

    private long club;
    private String asha;
    private String ravi;

    @BeforeEach
    void users() {
        club = organizer("Club");
        asha = studentToken(student("Asha"));
        ravi = studentToken(student("Ravi"));
    }

    private RestTestClient.ResponseSpec cancel(long id, String token) {
        return call(HttpMethod.DELETE, "/api/events/" + id + "/registration", token);
    }

    private void insertRegistration(long eventId, long studentId) {
        db.sql("INSERT INTO registrations (event_id, student_id, registered_at) VALUES (:event, :student, now())")
                .param("event", eventId).param("student", studentId).update();
    }

    @Test
    void registeringTakesASeatAndAppearsInMyRegistrations() {
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 2);
        register(id, asha).expectStatus().isCreated().expectBody()
                .jsonPath("$.registeredAt").exists()
                .jsonPath("$.event.id").isEqualTo(id)
                .jsonPath("$.event.seatsLeft").isEqualTo(1);

        get("/api/me/registrations", asha).expectBody()
                .jsonPath("$.length()").isEqualTo(1).jsonPath("$[0].event.title").isEqualTo("Talk");
        get("/api/me/registrations", ravi).expectBody().json("[]");
    }

    @Test
    void secondRegistrationIsRejectedEvenWhenTheEventIsFull() {
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 1);
        register(id, asha).expectStatus().isCreated();
        expectError(register(id, asha), 409, "ALREADY_REGISTERED");
        expectError(register(id, ravi), 409, "EVENT_FULL");
        assertThat(registrationCount(id)).isEqualTo(1);
    }

    /** The service checks first, so only a direct insert shows that the database refuses a duplicate too. */
    @Test
    void theDatabaseItselfRejectsASecondRegistrationRow() {
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        long meera = student("Meera");
        insertRegistration(id, meera);

        assertThatThrownBy(() -> insertRegistration(id, meera))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("uq_registrations_event_student");
    }

    @Test
    void myRegistrationsIncludePastEventsInStartOrder() {
        long meera = student("Meera");
        insertRegistration(event(club, "Later", "PUBLISHED", TOMORROW.plusSeconds(3600), 5), meera);
        insertRegistration(event(club, "Past", "PUBLISHED", YESTERDAY, 5), meera);
        insertRegistration(event(club, "Soon", "PUBLISHED", TOMORROW, 5), meera);

        get("/api/me/registrations", studentToken(meera)).expectBody()
                .jsonPath("$.length()").isEqualTo(3)
                .jsonPath("$[0].event.title").isEqualTo("Past")
                .jsonPath("$[1].event.title").isEqualTo("Soon")
                .jsonPath("$[2].event.title").isEqualTo("Later");
    }

    @Test
    void closedStartedAndMissingEventsAreRejected() {
        expectError(register(event(club, "Closed", "CLOSED", TOMORROW, 5), asha), 409, "REGISTRATION_CLOSED");
        expectError(register(event(club, "Started", "PUBLISHED", YESTERDAY, 5), asha), 409, "EVENT_STARTED");
        expectError(register(999, asha), 404, "EVENT_NOT_FOUND");
    }

    @Test
    void cancellingFreesTheSeatAndAllowsRegisteringAgain() {
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 1);
        register(id, asha).expectStatus().isCreated();
        cancel(id, asha).expectStatus().isNoContent();
        expectError(cancel(id, asha), 404, "REGISTRATION_NOT_FOUND");
        register(id, ravi).expectStatus().isCreated();
        expectError(register(id, asha), 409, "EVENT_FULL");
        cancel(id, ravi).expectStatus().isNoContent();
        register(id, asha).expectStatus().isCreated();
    }

    @Test
    void cancellingOnlyAffectsYourOwnRegistration() {
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        register(id, asha).expectStatus().isCreated();
        expectError(cancel(id, ravi), 404, "REGISTRATION_NOT_FOUND");
        assertThat(registrationCount(id)).isEqualTo(1);
    }

    @Test
    void cancellingWorksAfterClosingButNotAfterTheStart() {
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        register(id, asha).expectStatus().isCreated();
        register(id, ravi).expectStatus().isCreated();

        db.sql("UPDATE events SET status = 'CLOSED'").update();
        cancel(id, asha).expectStatus().isNoContent();

        db.sql("UPDATE events SET starts_at = now() - interval '1 minute'").update();
        expectError(cancel(id, ravi), 409, "EVENT_STARTED");
    }
}
