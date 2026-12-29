package com.campusflow.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Some fields are missing or invalid."),
    PASSWORD_TOO_LONG(HttpStatus.BAD_REQUEST, "The password must not be longer than 72 bytes."),

    BAD_CREDENTIALS(HttpStatus.UNAUTHORIZED, "The email or password is incorrect."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "A valid access token is required."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Your role does not allow this action."),

    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "Event not found."),
    REGISTRATION_NOT_FOUND(HttpStatus.NOT_FOUND, "You are not registered for this event."),

    EMAIL_TAKEN(HttpStatus.CONFLICT, "An account with this email already exists."),
    ALREADY_REGISTERED(HttpStatus.CONFLICT, "You are already registered for this event."),
    REGISTRATION_CLOSED(HttpStatus.CONFLICT, "Registrations for this event are closed."),
    EVENT_STARTED(HttpStatus.CONFLICT, "This event has already started."),
    EVENT_FULL(HttpStatus.CONFLICT, "This event is full."),
    CAPACITY_BELOW_REGISTERED(HttpStatus.CONFLICT, "Capacity cannot be lower than the number of registered students."),
    INVALID_STATUS(HttpStatus.CONFLICT, "The event's current status does not allow this action."),

    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
