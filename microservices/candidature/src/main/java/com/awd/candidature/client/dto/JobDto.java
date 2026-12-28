package com.awd.candidature.client.dto;

import java.time.LocalDate;

/** Job as returned by the JOB microservice. Its category is not needed here, so it is ignored. */
public record JobDto(Long id, String name, String description, boolean available, LocalDate date) {
}
