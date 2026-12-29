package com.campusflow.saved;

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

/** Used only in queries. Rows are written by SavedEventRepository.save, which needs ON CONFLICT. */
@Entity
@Table(name = "saved_events")
public class SavedEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Event event;

    private Instant savedAt;
}
