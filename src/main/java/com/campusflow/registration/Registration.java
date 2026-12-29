package com.campusflow.registration;

import java.time.Instant;

import com.campusflow.auth.User;
import com.campusflow.event.Event;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "registrations")
public class Registration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User student;

    private Instant registeredAt;

    protected Registration() {
    }

    Registration(Event event, User student) {
        this.event = event;
        this.student = student;
        this.registeredAt = Instant.now();
    }

    Event getEvent() {
        return event;
    }
}
