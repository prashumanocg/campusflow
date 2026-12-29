package com.campusflow.registration;

import java.util.List;

import com.campusflow.auth.UserRepository;
import com.campusflow.common.ApiException;
import com.campusflow.common.ErrorCode;
import com.campusflow.event.Event;
import com.campusflow.event.EventRepository;
import com.campusflow.event.EventStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class RegistrationService {

    private final RegistrationRepository registrations;
    private final EventRepository events;
    private final UserRepository users;

    RegistrationService(RegistrationRepository registrations, EventRepository events, UserRepository users) {
        this.registrations = registrations;
        this.events = events;
        this.users = users;
    }

    /**
     * The row lock makes requests for the same event take turns, so nobody else can add a registration
     * between the count and the insert. READ_COMMITTED is required: the count must see rows committed
     * while this request was waiting for the lock.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    RegistrationResponse register(long studentId, long eventId) {
        Event event = events.lockVisible(eventId)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
        if (registrations.existsByEventIdAndStudentId(eventId, studentId)) {
            throw new ApiException(ErrorCode.ALREADY_REGISTERED);
        }
        if (event.getStatus() == EventStatus.CLOSED) {
            throw new ApiException(ErrorCode.REGISTRATION_CLOSED);
        }
        if (event.hasStarted()) {
            throw new ApiException(ErrorCode.EVENT_STARTED);
        }
        if (registrations.countByEventId(eventId) >= event.getCapacity()) {
            throw new ApiException(ErrorCode.EVENT_FULL);
        }
        registrations.save(new Registration(event, users.getReferenceById(studentId)));
        return registrations.findResponse(eventId, studentId);
    }

    @Transactional
    void cancel(long studentId, long eventId) {
        Registration registration = registrations.findByEventIdAndStudentId(eventId, studentId)
                .orElseThrow(() -> new ApiException(ErrorCode.REGISTRATION_NOT_FOUND));
        if (registration.getEvent().hasStarted()) {
            throw new ApiException(ErrorCode.EVENT_STARTED);
        }
        if (registrations.deleteRegistration(eventId, studentId) == 0) {
            throw new ApiException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
    }

    List<RegistrationResponse> listForStudent(long studentId) {
        return registrations.findAllForStudent(studentId);
    }

    List<RegistrantResponse> listRegistrants(long organizerId, long eventId) {
        if (!events.existsByIdAndOrganizerId(eventId, organizerId)) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }
        return registrations.findRegistrants(eventId);
    }
}
