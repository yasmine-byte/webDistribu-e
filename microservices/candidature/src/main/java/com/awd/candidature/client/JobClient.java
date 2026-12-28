package com.awd.candidature.client;

import com.awd.candidature.client.dto.JobDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** name = service name in Eureka: no URL and no port here. */
@FeignClient(name = "JOB")
public interface JobClient {

    @GetMapping("/api/jobs/{id}")
    JobDto findById(@PathVariable("id") Long id);
}
