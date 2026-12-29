package com.campusflow.event;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record EventRequest(
        @NotBlank @Size(max = 150) String title,
        @NotBlank @Size(max = 5000) String description,
        @NotNull Category category,
        @NotBlank @Size(max = 150) String venue,
        @NotNull @Future Instant startsAt,
        @NotNull Instant endsAt,
        @NotNull @Min(1) @Max(5000) Integer capacity) {

    @JsonIgnore
    @AssertTrue(message = "endsAt must be after startsAt")
    public boolean isTimeRange() {
        return startsAt == null || endsAt == null || endsAt.isAfter(startsAt);
    }
}
