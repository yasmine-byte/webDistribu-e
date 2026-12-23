package com.awd.job.health;

import com.awd.job.repository.JobRepository;
import org.springframework.boot.actuate.health.AbstractHealthIndicator;
import org.springframework.boot.actuate.health.Health;
import org.springframework.stereotype.Component;

/**
 * Custom health component, shown as "offres" in /actuator/health.
 * It checks that the job table can really be read: the default "db" component stays UP
 * when the server answers but the table is missing. Any exception makes the component DOWN.
 */
@Component
public class OffresHealthIndicator extends AbstractHealthIndicator {

    private final JobRepository jobRepository;

    public OffresHealthIndicator(JobRepository jobRepository) {
        super("The job table cannot be read");
        this.jobRepository = jobRepository;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        builder.up().withDetail("total", jobRepository.count());
    }
}
