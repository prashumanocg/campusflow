package com.campusflow.event;

import java.util.List;

import com.campusflow.common.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organizer/events")
@Tag(name = "4. Organizer")
class OrganizerEventController {

    private final OrganizerEventService service;

    OrganizerEventController(OrganizerEventService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a draft event")
    EventResponse create(@CurrentUserId Long organizerId, @Valid @RequestBody EventRequest request) {
        return service.create(organizerId, request);
    }

    @GetMapping
    @Operation(summary = "List your events, drafts included")
    List<EventResponse> list(@CurrentUserId Long organizerId) {
        return service.list(organizerId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one of your events", description = "Errors: 404 EVENT_NOT_FOUND")
    EventResponse get(@CurrentUserId Long organizerId, @PathVariable long id) {
        return service.get(organizerId, id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit an event",
            description = "Errors: 404 EVENT_NOT_FOUND, 409 EVENT_STARTED, 409 CAPACITY_BELOW_REGISTERED")
    EventResponse update(@CurrentUserId Long organizerId, @PathVariable long id,
            @Valid @RequestBody EventRequest request) {
        return service.update(organizerId, id, request);
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "Publish a draft",
            description = "Errors: 404 EVENT_NOT_FOUND, 409 INVALID_STATUS, 409 EVENT_STARTED")
    EventResponse publish(@CurrentUserId Long organizerId, @PathVariable long id) {
        return service.publish(organizerId, id);
    }

    @PostMapping("/{id}/close-registrations")
    @Operation(summary = "Close registrations", description = "Errors: 404 EVENT_NOT_FOUND, 409 INVALID_STATUS")
    EventResponse closeRegistrations(@CurrentUserId Long organizerId, @PathVariable long id) {
        return service.closeRegistrations(organizerId, id);
    }
}
