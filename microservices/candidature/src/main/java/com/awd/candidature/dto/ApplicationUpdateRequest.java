package com.awd.candidature.dto;

import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Both fields are optional: a missing field keeps its current value. */
public record ApplicationUpdateRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "motivation cannot be blank")
        @Size(max = 2000, message = "motivation must be at most 2000 characters") String motivation,
        @PastOrPresent(message = "applicationDate cannot be in the future") LocalDate applicationDate
) {
}
