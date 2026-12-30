package com.campusflow;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

class AuthTest extends IntegrationTest {

    private RestTestClient.ResponseSpec signup(String email, String password) {
        return call(HttpMethod.POST, "/api/auth/signup", null,
                Map.of("email", email, "password", password, "fullName", "Asha Rao"));
    }

    private RestTestClient.ResponseSpec login(String email, String password) {
        return call(HttpMethod.POST, "/api/auth/login", null, Map.of("email", email, "password", password));
    }

    @Test
    void signupThenLoginGivesATokenThatWorks() {
        signup("Asha@Example.com", "correct-horse").expectStatus().isCreated().expectBody()
                .jsonPath("$.email").isEqualTo("asha@example.com")
                .jsonPath("$.role").isEqualTo("STUDENT")
                .jsonPath("$.password").doesNotExist()
                .jsonPath("$.passwordHash").doesNotExist();

        Map<?, ?> body = login("ASHA@example.com", "correct-horse").expectStatus().isOk()
                .expectBody(Map.class).returnResult().getResponseBody();
        assertThat(body.get("expiresInSeconds")).isEqualTo(3600);

        get("/api/me/registrations", (String) body.get("accessToken")).expectStatus().isOk();
    }

    @Test
    void passwordIsStoredAsABcryptHash() {
        signup("asha@example.com", "correct-horse").expectStatus().isCreated();
        assertThat(db.sql("SELECT password_hash FROM users").query(String.class).single()).startsWith("$2");
    }

    @Test
    void roleInTheSignupRequestIsIgnored() {
        call(HttpMethod.POST, "/api/auth/signup", null, Map.of("email", "asha@example.com",
                "password", "correct-horse", "fullName", "Asha Rao", "role", "ORGANIZER"))
                .expectStatus().isCreated().expectBody().jsonPath("$.role").isEqualTo("STUDENT");
    }

    @Test
    void emailCanOnlyBeUsedOnceWhateverItsCase() {
        signup("asha@example.com", "correct-horse").expectStatus().isCreated();
        expectError(signup("ASHA@example.com", "another-password"), 409, "EMAIL_TAKEN");
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() {
        signup("asha@example.com", "correct-horse");
        expectError(login("asha@example.com", "wrong-password"), 401, "BAD_CREDENTIALS");
        expectError(login("nobody@example.com", "correct-horse"), 401, "BAD_CREDENTIALS");
        expectError(login("asha@example.com", "x".repeat(200)), 401, "BAD_CREDENTIALS");
    }

    @Test
    void invalidSignupNamesEachBadField() {
        call(HttpMethod.POST, "/api/auth/signup", null, Map.of("email", "not-an-email", "password", "short"))
                .expectStatus().isBadRequest().expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_FAILED")
                .jsonPath("$.errors.email").exists()
                .jsonPath("$.errors.password").exists()
                .jsonPath("$.errors.fullName").exists();
    }

    @Test
    void passwordLimitIsMeasuredInBytes() {
        // 40 characters, but 80 bytes in UTF-8.
        expectError(signup("asha@example.com", "é".repeat(40)), 400, "PASSWORD_TOO_LONG");
    }

    @Test
    void expiredTokenIsRejected() {
        String expired = token(student("Asha"), "STUDENT", Instant.now().minusSeconds(300));
        expectError(get("/api/events", expired), 401, "UNAUTHENTICATED");
    }

    @Test
    void tamperedTokenIsRejected() {
        String[] student = studentToken(student("Asha")).split("\\.");
        String[] organizer = organizerToken(organizer("Club")).split("\\.");
        String forged = student[0] + "." + organizer[1] + "." + student[2];
        expectError(get("/api/organizer/events", forged), 401, "UNAUTHENTICATED");
        expectError(get("/api/events", "not-a-token"), 401, "UNAUTHENTICATED");
    }

    @Test
    void tokenOfAUserWhoNoLongerExistsIsRejected() {
        long eventId = event(organizer("Club"), "Hackathon", "PUBLISHED", TOMORROW, 10);
        long asha = student("Asha");
        long oldClub = organizer("OldClub");
        String student = studentToken(asha);
        String organizer = organizerToken(oldClub);
        get("/api/me/registrations", student).expectStatus().isOk();
        get("/api/organizer/events", organizer).expectStatus().isOk();

        db.sql("DELETE FROM users WHERE id IN (:ids)").param("ids", List.of(asha, oldClub)).update();

        expectError(register(eventId, student), 401, "UNAUTHENTICATED");
        expectError(call(HttpMethod.PUT, "/api/events/" + eventId + "/save", student), 401, "UNAUTHENTICATED");
        expectError(get("/api/me/registrations", student), 401, "UNAUTHENTICATED");
        expectError(call(HttpMethod.POST, "/api/organizer/events", organizer, eventBody("Ghost event", 10)),
                401, "UNAUTHENTICATED");
        expectError(get("/api/organizer/events", organizer), 401, "UNAUTHENTICATED");
    }
}
