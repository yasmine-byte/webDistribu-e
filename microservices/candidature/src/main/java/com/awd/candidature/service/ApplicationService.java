package com.awd.candidature.service;

import com.awd.candidature.dto.ApplicationRequest;
import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.entity.Application;
import com.awd.candidature.exception.ConflictException;
import com.awd.candidature.exception.ResourceNotFoundException;
import com.awd.candidature.repository.ApplicationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * The candidate and the job are not checked yet: they belong to other microservices.
 * This will be done by calling CANDIDAT and JOB through Eureka (OpenFeign).
 */
@Service
@Transactional
public class ApplicationService {

    private final ApplicationRepository repository;

    public ApplicationService(ApplicationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> findAll() {
        return repository.findAll().stream().map(ApplicationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse findById(Long id) {
        return ApplicationResponse.from(getApplication(id));
    }

    public ApplicationResponse create(ApplicationRequest request) {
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

    public void delete(Long id) {
        repository.delete(getApplication(id));
    }

    private Application getApplication(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application", id));
    }
}
