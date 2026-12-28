package com.awd.candidature.client;

import com.awd.candidature.client.dto.Candidate;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** name = service name in Eureka: no URL and no port here. */
@FeignClient(name = "CANDIDAT")
public interface CandidatClient {

    @GetMapping("/api/candidates/{id}")
    Candidate findById(@PathVariable("id") Long id);
}
