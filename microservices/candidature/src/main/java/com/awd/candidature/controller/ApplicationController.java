package com.awd.candidature.controller;

import com.awd.candidature.client.dto.Candidate;
import com.awd.candidature.dto.ApplicationDetailsResponse;
import com.awd.candidature.dto.ApplicationRequest;
import com.awd.candidature.dto.ApplicationResponse;
import com.awd.candidature.dto.ApplicationUpdateRequest;
import com.awd.candidature.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/mic3/candidature")
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @GetMapping("/hello")
    public String hello() {
        return "hello I'm microservice candidature";
    }

    /** Guided demo: reads a candidate from CANDIDAT through OpenFeign. */
    @GetMapping("/candidat/{id}")
    public Candidate getCandidat(@PathVariable("id") Long id) {
        return service.getCandidate(id);
    }

    @GetMapping("/applications")
    public List<ApplicationResponse> search(@RequestParam(required = false) Long candidateId,
                                            @RequestParam(required = false) Long jobId) {
        return service.search(candidateId, jobId);
    }

    @GetMapping("/applications/{id}")
    public ApplicationDetailsResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping("/applications")
    public ResponseEntity<ApplicationResponse> create(@Valid @RequestBody ApplicationRequest request) {
        ApplicationResponse created = service.create(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri()).body(created);
    }

    @PutMapping("/applications/{id}")
    public ApplicationResponse update(@PathVariable Long id, @Valid @RequestBody ApplicationUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/applications/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
