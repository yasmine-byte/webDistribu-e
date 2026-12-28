package com.awd.candidat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Only the decoding of the token is mocked, so Keycloak is not needed. The roles are read by SecurityConfig. */
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
class CandidatSecurityTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {
        when(jwtDecoder.decode("ahmed")).thenReturn(token(Map.of("candidat-service", Map.of("roles", List.of("admin")))));
        when(jwtDecoder.decode("amine")).thenReturn(token(Map.of("candidat-service", Map.of("roles", List.of("user")))));
        // "admin" on another client gives no right here
        when(jwtDecoder.decode("gateway")).thenReturn(token(Map.of("gateway", Map.of("roles", List.of("admin")))));
        when(jwtDecoder.decode("invalid")).thenThrow(new BadJwtException("Invalid signature"));
    }

    private static Jwt token(Map<String, Object> resourceAccess) {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("test")
                .claim("resource_access", resourceAccess).build();
    }

    private static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder createCandidate() {
        return post("/api/candidates").contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstname\":\"Sami\",\"lastname\":\"Ben\",\"email\":\"sami@example.com\"}");
    }

    @Test
    void withoutValidTokenReturns401() throws Exception {
        mvc.perform(get("/api/candidates")).andExpect(status().isUnauthorized());
        mvc.perform(createCandidate()).andExpect(status().isUnauthorized());
        mvc.perform(as("invalid", get("/api/candidates"))).andExpect(status().isUnauthorized());
    }

    @Test
    void anyValidTokenCanRead() throws Exception {
        for (String token : List.of("ahmed", "amine", "gateway")) {
            mvc.perform(as(token, get("/api/candidates"))).andExpect(status().isOk());
            mvc.perform(as(token, get("/api/addresses"))).andExpect(status().isOk());
        }
    }

    @Test
    void onlyAdminCanWrite() throws Exception {
        for (String token : List.of("amine", "gateway")) {
            mvc.perform(as(token, createCandidate())).andExpect(status().isForbidden());
            mvc.perform(as(token, delete("/api/candidates/999"))).andExpect(status().isForbidden());
            mvc.perform(as(token, put("/api/candidates/999/address/1"))).andExpect(status().isForbidden());
            mvc.perform(as(token, delete("/api/candidates/999/address"))).andExpect(status().isForbidden());
            mvc.perform(as(token, delete("/api/addresses/999"))).andExpect(status().isForbidden());
        }
        mvc.perform(as("ahmed", createCandidate())).andExpect(status().isCreated());
        mvc.perform(as("ahmed", delete("/api/candidates/999"))).andExpect(status().isNotFound());
        mvc.perform(as("ahmed", delete("/api/addresses/999"))).andExpect(status().isNotFound());
    }

    @Test
    void actuatorAndSwaggerStayOpen() throws Exception {
        mvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
