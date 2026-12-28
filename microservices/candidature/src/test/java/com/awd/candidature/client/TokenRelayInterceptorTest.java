package com.awd.candidature.client;

import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class TokenRelayInterceptorTest {

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final RequestTemplate template = new RequestTemplate();

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void forwardsTheToken() {
        request.addHeader("Authorization", "Bearer abc");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        new TokenRelayInterceptor().apply(template);
        assertThat(template.headers().get("Authorization")).containsExactly("Bearer abc");
    }

    @Test
    void addsNothingWithoutToken() {
        new TokenRelayInterceptor().apply(template); // outside of an HTTP request
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        new TokenRelayInterceptor().apply(template);
        assertThat(template.headers()).doesNotContainKey("Authorization");
    }
}
