package com.awd.candidature.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** applicationDate is optional and defaults to today. */
public record ApplicationRequest(
        @NotNull(message = "candidateId is required") Long candidateId,
        @NotNull(message = "jobId is required") Long jobId,
        @NotBlank(message = "motivation is required")
        @Size(max = 2000, message = "motivation must be at most 2000 characters") String motivation,
        @PastOrPresent(message = "applicationDate cannot be in the future") LocalDate applicationDate
) {
}
