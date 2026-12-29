package com.campusflow.event;

import java.time.Instant;

public record EventResponse(
        Long id,
        String title,
        String description,
        Category category,
        String venue,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        long seatsLeft,
        EventStatus status,
        String organizerName) {

    /** JPQL that builds this record in one query. Expects the aliases e (event) and o (its organizer). */
    public static final String JPQL = """
            new com.campusflow.event.EventResponse(
                e.id, e.title, e.description, e.category, e.venue, e.startsAt, e.endsAt, e.capacity,
                e.capacity - (select count(seat) from Registration seat where seat.event = e),
                e.status, o.fullName)
            """;
}
