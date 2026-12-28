package com.awd.candidature;

import com.awd.candidature.client.CandidatClient;
import com.awd.candidature.client.JobClient;
import com.awd.candidature.client.dto.Address;
import com.awd.candidature.client.dto.Candidate;
import com.awd.candidature.client.dto.JobDto;
import com.awd.candidature.repository.ApplicationRepository;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import feign.RetryableException;
import feign.codec.DecodeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** CANDIDAT and JOB are replaced by mocks: neither Eureka nor the other services are needed. */
@SpringBootTest
@AutoConfigureMockMvc
class CandidatureApiIntegrationTest {

    private static final String URL = "/mic3/candidature/applications";
    private static final Request REQUEST = Request.create(Request.HttpMethod.GET, "http://REMOTE", Map.of(),
            null, null, new RequestTemplate());

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationRepository repository;

    @MockitoBean
    private CandidatClient candidatClient;

    @MockitoBean
    private JobClient jobClient;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        when(candidatClient.findById(1L)).thenReturn(new Candidate(1L, "Badia", "Abouhdid", "badia@example.com",
                new Address(1L, "Avenue Habib Bourguiba", "12B", "1001", 1L)));
        when(jobClient.findById(1L)).thenReturn(new JobDto(1L, "Java Developer", "Spring", true, LocalDate.of(2026, 9, 1)));
        when(jobClient.findById(4L)).thenReturn(new JobDto(4L, "Data Engineer", "ETL", false, LocalDate.of(2026, 7, 15)));
        FeignException.NotFound notFound = new FeignException.NotFound("404", REQUEST, null, null);
        when(candidatClient.findById(99L)).thenThrow(notFound);
        when(jobClient.findById(99L)).thenThrow(notFound);
    }

    private ResultActions apply(long candidateId, long jobId) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"candidateId\":" + candidateId + ",\"jobId\":" + jobId + ",\"motivation\":\"Motivated\"}"));
    }

    @Test
    void applyOnlyOnceToTheSameJob() throws Exception {
        apply(1, 1).andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.applicationDate").value(LocalDate.now().toString()));
        apply(1, 1).andExpect(status().isConflict());
    }

    @Test
    void unknownCandidateOrJobReturns404() throws Exception {
        apply(99, 1).andExpect(status().isNotFound()).andExpect(jsonPath("$.detail", containsString("Candidate")));
        apply(1, 99).andExpect(status().isNotFound()).andExpect(jsonPath("$.detail", containsString("Job")));
    }

    @Test
    void closedJobReturns409() throws Exception {
        apply(1, 4).andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("not available")));
    }

    @Test
    void invalidRequestReturns400() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.motivation").exists());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\":1,\"jobId\":1,\"motivation\":\"M\",\"applicationDate\":\""
                                + LocalDate.now().plusDays(1) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.applicationDate").exists());
    }

    @Test
    void remoteFailuresReturn503Or502() throws Exception {
        when(candidatClient.findById(2L)).thenThrow(
                new RetryableException(-1, "Connection refused", Request.HttpMethod.GET, (Long) null, REQUEST));
        when(candidatClient.findById(3L)).thenThrow(
                new FeignException.ServiceUnavailable("No instance", REQUEST, null, null));
        when(candidatClient.findById(4L)).thenThrow(new DecodeException(200, "Unreadable JSON", REQUEST));
        apply(2, 1).andExpect(status().isServiceUnavailable());
        apply(3, 1).andExpect(status().isServiceUnavailable());
        apply(4, 1).andExpect(status().isBadGateway());
    }

    @Test
    void missingTokenReturns401() throws Exception {
        when(candidatClient.findById(5L)).thenThrow(new FeignException.Unauthorized("401", REQUEST, null, null));
        apply(5, 1).andExpect(status().isUnauthorized());
    }

    @Test
    void readUpdateFilterAndDelete() throws Exception {
        apply(1, 1).andExpect(status().isCreated());
        long id = repository.findAll().get(0).getId();

        mvc.perform(get(URL + "/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.candidate.address.zipCode").value("1001"))
                .andExpect(jsonPath("$.job.name").value("Java Developer"));

        mvc.perform(get(URL).param("candidateId", "1").param("jobId", "1")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(URL).param("jobId", "2")).andExpect(jsonPath("$.length()").value(0));

        mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"motivation\":\"New\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.motivation").value("New"))
                .andExpect(jsonPath("$.applicationDate").value(LocalDate.now().toString()));
        mvc.perform(put(URL + "/" + id).contentType(MediaType.APPLICATION_JSON).content("{\"motivation\":\"  \"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(delete(URL + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(URL + "/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void demoEndpointHelloAndHealth() throws Exception {
        mvc.perform(get("/mic3/candidature/candidat/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.address.street").value("Avenue Habib Bourguiba"));
        mvc.perform(get("/mic3/candidature/hello")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }
}
