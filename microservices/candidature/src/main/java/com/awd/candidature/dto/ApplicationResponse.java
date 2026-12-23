package com.awd.candidature.dto;

import com.awd.candidature.entity.Application;

import java.time.LocalDate;

public record ApplicationResponse(Long id, LocalDate applicationDate, String motivation, Long candidateId, Long jobId) {

    public static ApplicationResponse from(Application a) {
        return new ApplicationResponse(a.getId(), a.getApplicationDate(), a.getMotivation(), a.getCandidateId(), a.getJobId());
    }
}
