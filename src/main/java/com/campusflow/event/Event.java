package com.campusflow.event;

import java.time.Instant;

import com.campusflow.auth.User;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User organizer;

    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    private Category category;

    private String venue;

    private Instant startsAt;

    private Instant endsAt;

    private int capacity;

    @Enumerated(EnumType.STRING)
    private EventStatus status = EventStatus.DRAFT;

    protected Event() {
    }

    Event(User organizer, EventRequest details) {
        this.organizer = organizer;
        update(details);
    }

    void update(EventRequest details) {
        title = details.title().strip();
        description = details.description().strip();
        category = details.category();
        venue = details.venue().strip();
        startsAt = details.startsAt();
        endsAt = details.endsAt();
        capacity = details.capacity();
    }

    void setStatus(EventStatus status) {
        this.status = status;
    }

    public boolean hasStarted() {
        return !startsAt.isAfter(Instant.now());
    }

    public Long getId() {
        return id;
    }

    public int getCapacity() {
        return capacity;
    }

    public EventStatus getStatus() {
        return status;
    }
}
