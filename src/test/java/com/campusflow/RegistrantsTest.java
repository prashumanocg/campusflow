package com.campusflow;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RegistrantsTest extends IntegrationTest {

    @Test
    void ownerSeesRegistrantsInOrder() {
        long club = organizer("Club");
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        register(id, studentToken(student("Asha"))).expectStatus().isCreated();
        register(id, studentToken(student("Ravi"))).expectStatus().isCreated();

        get("/api/organizer/events/" + id + "/registrants", organizerToken(club)).expectStatus().isOk().expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].fullName").isEqualTo("Asha")
                .jsonPath("$[0].email").isEqualTo("asha@example.com")
                .jsonPath("$[1].fullName").isEqualTo("Ravi");
    }

    @Test
    void csvIsEscapedAndCannotCarryFormulas() {
        long club = organizer("Club");
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        long tricky = student("Tricky");
        long formula = student("Formula");
        db.sql("UPDATE users SET full_name = 'Rao, \"Ash\" அஷா' WHERE id = :id").param("id", tricky).update();
        db.sql("UPDATE users SET full_name = '=HYPERLINK(1)' WHERE id = :id").param("id", formula).update();
        register(id, studentToken(tricky)).expectStatus().isCreated();
        register(id, studentToken(formula)).expectStatus().isCreated();

        String csv = get("/api/organizer/events/" + id + "/registrants/export", organizerToken(club))
                .expectStatus().isOk()
                .expectHeader().valueEquals("Content-Type", "text/csv;charset=UTF-8")
                .expectHeader().valueEquals("Content-Disposition",
                        "attachment; filename=\"event-" + id + "-registrants.csv\"")
                .expectBody(String.class).returnResult().getResponseBody();

        String[] lines = csv.split("\r\n");
        assertThat(lines).hasSize(3);
        assertThat(lines[0]).isEqualTo("fullName,email,registeredAt");
        assertThat(lines[1]).startsWith("\"Rao, \"\"Ash\"\" அஷா\",\"tricky@example.com\",2");
        assertThat(lines[2]).startsWith("\"'=HYPERLINK(1)\",\"formula@example.com\",2");
    }

    @Test
    void csvNeutralisesTheOtherFormulaPrefixes() {
        long club = organizer("Club");
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        for (String name : List.of("+1+2", "-2+3", "@SUM(1)")) {
            register(id, studentToken(student(name))).expectStatus().isCreated();
        }

        assertThat(get("/api/organizer/events/" + id + "/registrants/export", organizerToken(club))
                .expectBody(String.class).returnResult().getResponseBody())
                .contains("\r\n\"'+1+2\",", "\r\n\"'-2+3\",", "\r\n\"'@SUM(1)\",");
    }

    @Test
    void exportOfAnEventWithoutRegistrationsHasOnlyTheHeader() {
        long club = organizer("Club");
        long id = event(club, "Talk", "PUBLISHED", TOMORROW, 5);
        assertThat(get("/api/organizer/events/" + id + "/registrants/export", organizerToken(club))
                .expectBody(String.class).returnResult().getResponseBody())
                .isEqualTo("fullName,email,registeredAt\r\n");
    }
}
