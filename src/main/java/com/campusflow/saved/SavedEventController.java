package com.campusflow.saved;

import java.util.List;

import com.campusflow.common.ApiException;
import com.campusflow.common.CurrentUserId;
import com.campusflow.common.ErrorCode;
import com.campusflow.event.EventRepository;
import com.campusflow.event.EventResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "3. Student actions")
class SavedEventController {

    private final SavedEventRepository savedEvents;
    private final EventRepository events;

    SavedEventController(SavedEventRepository savedEvents, EventRepository events) {
        this.savedEvents = savedEvents;
        this.events = events;
    }

    @PutMapping("/api/events/{id}/save")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Save an event", description = "Saving twice is fine. Errors: 404 EVENT_NOT_FOUND")
    void save(@CurrentUserId Long studentId, @PathVariable long id) {
        if (savedEvents.save(studentId, id) == 0 && events.findVisible(id).isEmpty()) {
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND);
        }
    }

    @DeleteMapping("/api/events/{id}/save")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unsave an event", description = "Succeeds even if the event was not saved.")
    void unsave(@CurrentUserId Long studentId, @PathVariable long id) {
        savedEvents.delete(studentId, id);
    }

    @GetMapping("/api/me/saved-events")
    @Operation(summary = "List your saved events, most recently saved first")
    List<EventResponse> mine(@CurrentUserId Long studentId) {
        return savedEvents.findAllForStudent(studentId);
    }
}
