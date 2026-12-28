package com.awd.candidature.service;

import com.awd.candidature.client.CandidatClient;
import com.awd.candidature.client.JobClient;
import com.awd.candidature.client.dto.Candidate;
import com.awd.candidature.client.dto.JobDto;
import com.awd.candidature.dto.ApplicationDetailsResponse;
import com.awd.candidature.dto.ApplicationRequest;
import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.dto.ApplicationUpdateRequest;
import com.awd.candidature.entity.Application;
import com.awd.candidature.exception.ConflictException;
import com.awd.candidature.exception.ResourceNotFoundException;
import com.awd.candidature.repository.ApplicationRepository;
import feign.FeignException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * The candidate and the job belong to other microservices: they are read with OpenFeign.
 * There is no @Transactional on this class, so that no database connection is held during
 * a remote call. Each repository method already runs in its own transaction.
 */
@Service
public class ApplicationService {

    private final ApplicationRepository repository;
    private final CandidatClient candidatClient;
    private final JobClient jobClient;

    public ApplicationService(ApplicationRepository repository, CandidatClient candidatClient, JobClient jobClient) {
        this.repository = repository;
        this.candidatClient = candidatClient;
        this.jobClient = jobClient;
    }

    /** Lists applications, optionally filtered by candidate and/or job. */
    public List<ApplicationResponse> search(Long candidateId, Long jobId) {
        return repository.search(candidateId, jobId).stream().map(ApplicationResponse::from).toList();
    }

    /** One application with its candidate and its job (2 Feign calls). */
    public ApplicationDetailsResponse findById(Long id) {
        Application application = getApplication(id);
        return ApplicationDetailsResponse.from(application,
                getCandidate(application.getCandidateId()), getJob(application.getJobId()));
    }

    /** Rule 5 (date not in the future) is checked by the validation of ApplicationRequest. */
    public ApplicationResponse create(ApplicationRequest request) {
        getCandidate(request.candidateId());      // rule 1: 404 if the candidate does not exist
        JobDto job = getJob(request.jobId());     // rule 2: 404 if the job does not exist
        if (!job.available()) {                   // rule 3
            throw new ConflictException("Job " + job.id() + " is not available");
        }
        // rule 4 (the unique constraint also covers two simultaneous requests)
        if (repository.existsByCandidateIdAndJobId(request.candidateId(), request.jobId())) {
            throw new ConflictException("Candidate " + request.candidateId() + " already applied to job " + request.jobId());
        }
        Application application = new Application();
        application.setCandidateId(request.candidateId());
        application.setJobId(request.jobId());
        application.setMotivation(request.motivation());
        application.setApplicationDate(request.applicationDate() != null ? request.applicationDate() : LocalDate.now());
        return ApplicationResponse.from(repository.save(application));
    }

    /** Changes the motivation and/or the date. The candidate and the job cannot change. */
    public ApplicationResponse update(Long id, ApplicationUpdateRequest request) {
        Application application = getApplication(id);
        if (request.motivation() != null) {
            application.setMotivation(request.motivation());
        }
        if (request.applicationDate() != null) {
            application.setApplicationDate(request.applicationDate());
        }
        return ApplicationResponse.from(repository.save(application));
    }

    public void delete(Long id) {
        repository.delete(getApplication(id));
    }

    public Candidate getCandidate(Long id) {
        try {
            return candidatClient.findById(id);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Candidate", id);
        }
    }

    private JobDto getJob(Long id) {
        try {
            return jobClient.findById(id);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Job", id);
        }
    }

    private Application getApplication(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application", id));
    }
}
