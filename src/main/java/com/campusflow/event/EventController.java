package com.campusflow.event;

import java.time.Instant;

import com.campusflow.common.ApiException;
import com.campusflow.common.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events")
@Tag(name = "2. Browse events")
class EventController {

    private final EventRepository events;

    EventController(EventRepository events) {
        this.events = events;
    }

    @GetMapping
    @Operation(summary = "Browse and search upcoming events",
            description = "q matches title, description and venue. Drafts and events that have started are left out.")
    PagedModel<EventResponse> search(
            @RequestParam(defaultValue = "") @Size(max = 100) String q,
            @RequestParam(required = false) Category category,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        // Without escaping, a search for "100%" would treat the % as a wildcard.
        String escaped = q.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return new PagedModel<>(events.searchUpcoming(
                "%" + escaped + "%", category, Instant.now(), PageRequest.of(page, size)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one event", description = "Errors: 404 EVENT_NOT_FOUND")
    EventResponse get(@PathVariable long id) {
        return events.findVisible(id).orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND));
    }
}
