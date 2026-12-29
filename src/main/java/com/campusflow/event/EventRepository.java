package com.campusflow.event;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface EventRepository extends JpaRepository<Event, Long> {

    String SELECT_RESPONSE = "select " + EventResponse.JPQL + " from Event e join e.organizer o ";

    String UPCOMING = """
            where e.status <> EventStatus.DRAFT
              and e.startsAt > :now
              and (:category is null or e.category = :category)
              and (lower(e.title) like lower(:pattern) escape '!'
                or lower(e.description) like lower(:pattern) escape '!'
                or lower(e.venue) like lower(:pattern) escape '!')
            """;

    /** Locks the event row until the transaction ends. Anything that depends on capacity or status starts here. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id and e.status <> EventStatus.DRAFT")
    Optional<Event> lockVisible(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id and e.organizer.id = :organizerId")
    Optional<Event> lockOwned(long id, long organizerId);

    @Query(value = SELECT_RESPONSE + UPCOMING + " order by e.startsAt, e.id",
            countQuery = "select count(e) from Event e " + UPCOMING)
    Page<EventResponse> searchUpcoming(String pattern, Category category, Instant now, Pageable pageable);

    @Query(SELECT_RESPONSE + "where e.id = :id and e.status <> EventStatus.DRAFT")
    Optional<EventResponse> findVisible(long id);

    @Query(SELECT_RESPONSE + "where e.id = :id and o.id = :organizerId")
    Optional<EventResponse> findOwned(long id, long organizerId);

    @Query(SELECT_RESPONSE + "where o.id = :organizerId order by e.startsAt, e.id")
    List<EventResponse> findAllOwned(long organizerId);

    boolean existsByIdAndOrganizerId(long id, long organizerId);
}
