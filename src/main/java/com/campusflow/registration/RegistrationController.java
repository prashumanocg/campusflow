package com.campusflow.registration;

import java.util.List;

import com.campusflow.common.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "3. Student actions")
class RegistrationController {

    private final RegistrationService service;

    RegistrationController(RegistrationService service) {
        this.service = service;
    }

    @PostMapping("/api/events/{id}/registration")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register for an event", description = "Errors: 404 EVENT_NOT_FOUND, "
            + "409 ALREADY_REGISTERED, 409 REGISTRATION_CLOSED, 409 EVENT_STARTED, 409 EVENT_FULL")
    RegistrationResponse register(@CurrentUserId Long studentId, @PathVariable long id) {
        return service.register(studentId, id);
    }

    @DeleteMapping("/api/events/{id}/registration")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancel your registration",
            description = "Errors: 404 REGISTRATION_NOT_FOUND, 409 EVENT_STARTED")
    void cancel(@CurrentUserId Long studentId, @PathVariable long id) {
        service.cancel(studentId, id);
    }

    @GetMapping("/api/me/registrations")
    @Operation(summary = "List your registrations, past events included")
    List<RegistrationResponse> mine(@CurrentUserId Long studentId) {
        return service.listForStudent(studentId);
    }
}
