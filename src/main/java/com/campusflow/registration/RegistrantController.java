package com.campusflow.registration;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.campusflow.common.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organizer/events/{id}/registrants")
@Tag(name = "4. Organizer")
class RegistrantController {

    private final RegistrationService service;

    RegistrantController(RegistrationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List the students registered for your event", description = "Errors: 404 EVENT_NOT_FOUND")
    List<RegistrantResponse> list(@CurrentUserId Long organizerId, @PathVariable long id) {
        return service.listRegistrants(organizerId, id);
    }

    @GetMapping(path = "/export", produces = "text/csv")
    @Operation(summary = "Download the registrants as CSV", description = "Errors: 404 EVENT_NOT_FOUND")
    ResponseEntity<String> export(@CurrentUserId Long organizerId, @PathVariable long id) {
        String csv = RegistrantCsv.write(service.listRegistrants(organizerId, id));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"event-" + id + "-registrants.csv\"")
                .body(csv);
    }
}
