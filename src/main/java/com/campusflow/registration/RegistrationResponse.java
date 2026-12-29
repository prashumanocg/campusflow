package com.campusflow.registration;

import java.time.Instant;

import com.campusflow.event.EventResponse;

public record RegistrationResponse(Instant registeredAt, EventResponse event) {
}
