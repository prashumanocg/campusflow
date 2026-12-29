package com.campusflow.registration;

import java.time.Instant;

public record RegistrantResponse(String fullName, String email, Instant registeredAt) {
}
