package com.awd.candidature.dto;

import com.awd.candidature.client.dto.Candidate;
import com.awd.candidature.client.dto.JobDto;
import com.awd.candidature.entity.Application;

import java.time.LocalDate;

/** One application with its candidate (from CANDIDAT) and its job (from JOB). */
public record ApplicationDetailsResponse(Long id, LocalDate applicationDate, String motivation,
                                         Candidate candidate, JobDto job) {

    public static ApplicationDetailsResponse from(Application a, Candidate candidate, JobDto job) {
        return new ApplicationDetailsResponse(a.getId(), a.getApplicationDate(), a.getMotivation(), candidate, job);
    }
}
