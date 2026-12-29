package com.campusflow;

import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.client.RestTestClient;

/** Starts the real application and a PostgreSQL container once, and empties the tables before each test. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"DB_PASSWORD=unused", "JWT_SECRET=only-for-tests-0123456789-0123456789"})
@Import(TestcontainersConfiguration.class)
abstract class IntegrationTest {

    static final Instant TOMORROW = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    static final Instant YESTERDAY = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

    @LocalServerPort
    private int port;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    JdbcClient db;

    private RestTestClient client;

    @BeforeEach
    void reset() {
        client = RestTestClient.bindToServer().build();
        db.sql("TRUNCATE users, events, registrations, saved_events RESTART IDENTITY CASCADE").update();
    }

    // ---- HTTP

    RestTestClient.ResponseSpec call(HttpMethod method, String path, String token) {
        return call(method, path, token, null);
    }

    RestTestClient.ResponseSpec call(HttpMethod method, String path, String token, Object body) {
        // A URI object is sent as it is. A String would have its % signs encoded a second time.
        RestTestClient.RequestBodySpec request = client.method(method).uri(URI.create("http://localhost:" + port + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        return request.exchange();
    }

    RestTestClient.ResponseSpec get(String path, String token) {
        return call(HttpMethod.GET, path, token);
    }

    RestTestClient.ResponseSpec register(long eventId, String token) {
        return call(HttpMethod.POST, "/api/events/" + eventId + "/registration", token);
    }

    static void expectError(RestTestClient.ResponseSpec response, int status, String code) {
        response.expectStatus().isEqualTo(status)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(status)
                .jsonPath("$.code").isEqualTo(code);
    }

    // ---- Users and tokens

    long student(String name) {
        return user(name, "STUDENT");
    }

    long organizer(String name) {
        return user(name, "ORGANIZER");
    }

    private long user(String name, String role) {
        return db.sql("""
                INSERT INTO users (email, password_hash, full_name, role)
                VALUES (lower(:name) || '@example.com', 'not-a-real-hash', :name, :role) RETURNING id
                """).param("name", name).param("role", role).query(Long.class).single();
    }

    String studentToken(long id) {
        return token(id, "STUDENT", Instant.now().plusSeconds(600));
    }

    String organizerToken(long id) {
        return token(id, "ORGANIZER", Instant.now().plusSeconds(600));
    }

    String token(long id, String role, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder().subject(String.valueOf(id)).claim("role", role)
                .issuedAt(expiresAt.minusSeconds(3600)).expiresAt(expiresAt).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    // ---- Events

    /** Inserts directly, so tests can also create events the API would refuse, such as ones in the past. */
    long event(long organizerId, String title, String status, Instant startsAt, int capacity) {
        return db.sql("""
                INSERT INTO events (organizer_id, title, description, category, venue, starts_at, ends_at, capacity, status)
                VALUES (:organizer, :title, 'A description', 'TECHNICAL', 'Anna Auditorium', :start::timestamptz,
                        :start::timestamptz + interval '2 hours', :capacity, :status) RETURNING id
                """)
                .param("organizer", organizerId).param("title", title).param("start", startsAt.toString())
                .param("capacity", capacity).param("status", status).query(Long.class).single();
    }

    static Map<String, Object> eventBody(String title, int capacity) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("description", "A description");
        body.put("category", "WORKSHOP");
        body.put("venue", "SJT 401");
        body.put("startsAt", TOMORROW.toString());
        body.put("endsAt", TOMORROW.plusSeconds(7200).toString());
        body.put("capacity", capacity);
        return body;
    }

    int registrationCount(long eventId) {
        return db.sql("SELECT count(*) FROM registrations WHERE event_id = :id").param("id", eventId)
                .query(Integer.class).single();
    }
}
