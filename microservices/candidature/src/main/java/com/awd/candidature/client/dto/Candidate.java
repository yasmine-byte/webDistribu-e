package com.awd.candidature.client.dto;

/** Candidate as returned by the CANDIDAT microservice. */
public record Candidate(Long id, String firstname, String lastname, String email, Address address) {
}
