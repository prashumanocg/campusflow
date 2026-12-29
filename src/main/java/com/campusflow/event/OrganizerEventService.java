package com.campusflow.event;

import java.util.List;

import com.campusflow.auth.UserRepository;
import com.campusflow.common.ApiException;
import com.campusflow.common.ErrorCode;
import com.campusflow.registration.RegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

// READ_COMMITTED for the same reason as RegistrationService.register: counts must be fresh after the lock.
@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class OrganizerEventService {

    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final UserRepository users;

    OrganizerEventService(EventRepository events, RegistrationRepository registrations, UserRepository users) {
        this.events = events;
        this.registrations = registrations;
        this.users = users;
    }

    EventResponse create(long organizerId, EventRequest request) {
        Event event = events.save(new Event(users.getReferenceById(organizerId), request));
        return get(organizerId, event.getId());
    }

    List<EventResponse> list(long organizerId) {
        return events.findAllOwned(organizerId);
    }

    EventResponse get(long organizerId, long eventId) {
        return events.findOwned(eventId, organizerId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
    }

    EventResponse update(long organizerId, long eventId, EventRequest request) {
        Event event = lockOwned(organizerId, eventId);
        // A draft whose start time has passed can still be fixed, because nobody has seen it.
        if (event.getStatus() != EventStatus.DRAFT && event.hasStarted()) {
            throw new ApiException(ErrorCode.EVENT_STARTED);
        }
        if (request.capacity() < registrations.countByEventId(eventId)) {
            throw new ApiException(ErrorCode.CAPACITY_BELOW_REGISTERED);
        }
        event.update(request);
        return get(organizerId, eventId);
    }

    EventResponse publish(long organizerId, long eventId) {
        Event event = lockOwned(organizerId, eventId);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new ApiException(ErrorCode.INVALID_STATUS);
        }
        if (event.hasStarted()) {
            throw new ApiException(ErrorCode.EVENT_STARTED);
        }
        event.setStatus(EventStatus.PUBLISHED);
        return get(organizerId, eventId);
    }

    EventResponse closeRegistrations(long organizerId, long eventId) {
        Event event = lockOwned(organizerId, eventId);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ApiException(ErrorCode.INVALID_STATUS);
        }
        event.setStatus(EventStatus.CLOSED);
        return get(organizerId, eventId);
    }

    private Event lockOwned(long organizerId, long eventId) {
        return events.lockOwned(eventId, organizerId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
    }
}
