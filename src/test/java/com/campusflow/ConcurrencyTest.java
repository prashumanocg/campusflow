package com.campusflow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrencyTest extends IntegrationTest {

    /** Runs all requests at the same moment and returns their status codes. */
    private List<Integer> together(List<Callable<Integer>> requests) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<Integer> request : requests) {
                results.add(pool.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            return statuses;
        }
    }

    private Callable<Integer> registering(long eventId, String token) {
        return () -> register(eventId, token).returnResult(Void.class).getStatus().value();
    }

    private List<Callable<Integer>> studentsRegistering(int count, long eventId) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            requests.add(registering(eventId, studentToken(student("Student" + i))));
        }
        return requests;
    }

    @RepeatedTest(3)
    void fiftyStudentsCannotOverbookTenSeats() throws Exception {
        fiftyStudentsCompeteFor(10);
    }

    /** Ten seats equals the default connection pool, so that test can pass without the lock. One seat rarely can. */
    @RepeatedTest(3)
    void fiftyStudentsCompetingForTheLastSeatGetOnlyOne() throws Exception {
        fiftyStudentsCompeteFor(1);
    }

    private void fiftyStudentsCompeteFor(int seats) throws Exception {
        long id = event(organizer("Club"), "Popular", "PUBLISHED", TOMORROW, seats);

        List<Integer> statuses = together(studentsRegistering(50, id));

        assertThat(Collections.frequency(statuses, 201)).isEqualTo(seats);
        assertThat(Collections.frequency(statuses, 409)).isEqualTo(50 - seats);
        assertThat(registrationCount(id)).isEqualTo(seats);
    }

    @Test
    void oneStudentClickingManyTimesGetsOneRegistration() throws Exception {
        long id = event(organizer("Club"), "Popular", "PUBLISHED", TOMORROW, 50);
        String token = studentToken(student("Asha"));

        List<Integer> statuses = together(Collections.nCopies(20, registering(id, token)));

        assertThat(Collections.frequency(statuses, 201)).isEqualTo(1);
        assertThat(Collections.frequency(statuses, 409)).isEqualTo(19);
        assertThat(registrationCount(id)).isEqualTo(1);
    }

    @RepeatedTest(5)
    void loweringCapacityDuringRegistrationNeverLeavesTheEventOverbooked() throws Exception {
        long club = organizer("Club");
        long id = event(club, "Popular", "PUBLISHED", TOMORROW, 30);
        String organizer = organizerToken(club);

        List<Callable<Integer>> requests = studentsRegistering(30, id);
        for (int capacity = 5; capacity <= 25; capacity += 5) {
            Object body = eventBody("Popular", capacity);
            requests.add(6 * capacity / 5 - 1, () -> call(HttpMethod.PUT, "/api/organizer/events/" + id, organizer, body)
                    .returnResult(Void.class).getStatus().value());
        }
        List<Integer> statuses = together(requests);

        assertThat(statuses).isSubsetOf(200, 201, 409);
        int capacity = db.sql("SELECT capacity FROM events").query(Integer.class).single();
        assertThat(registrationCount(id)).isPositive().isLessThanOrEqualTo(capacity);
    }

    @Test
    void cancellingTwiceAtOnceSucceedsOnce() throws Exception {
        long id = event(organizer("Club"), "Popular", "PUBLISHED", TOMORROW, 5);
        String token = studentToken(student("Asha"));
        register(id, token).expectStatus().isCreated();

        List<Integer> statuses = together(Collections.nCopies(10,
                () -> call(HttpMethod.DELETE, "/api/events/" + id + "/registration", token)
                        .returnResult(Void.class).getStatus().value()));

        assertThat(Collections.frequency(statuses, 204)).isEqualTo(1);
        assertThat(Collections.frequency(statuses, 404)).isEqualTo(9);
    }

    @Test
    void savingAndSigningUpAtOnceNeverFailsWithAServerError() throws Exception {
        long id = event(organizer("Club"), "Popular", "PUBLISHED", TOMORROW, 5);
        String token = studentToken(student("Asha"));
        assertThat(together(Collections.nCopies(20, () -> call(HttpMethod.PUT, "/api/events/" + id + "/save", token)
                .returnResult(Void.class).getStatus().value()))).containsOnly(204);

        Object signup = Map.of("email", "ravi@example.com", "password", "correct-horse", "fullName", "Ravi");
        List<Integer> statuses = together(Collections.nCopies(10,
                () -> call(HttpMethod.POST, "/api/auth/signup", null, signup)
                        .returnResult(Void.class).getStatus().value()));
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(1);
        assertThat(Collections.frequency(statuses, 409)).isEqualTo(9);
    }
}
