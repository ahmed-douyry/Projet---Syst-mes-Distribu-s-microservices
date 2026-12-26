package com.example.ebankservice.config;

import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FeignBearerTokenTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldForwardAuthenticatedJwtToCustomerService() {
        var jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("sub", "client-subject")
            .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        var request = new RequestTemplate();

        new FeignBearerToken().forwardBearerToken().apply(request);

        assertEquals("Bearer test-token", request.headers().get("Authorization").iterator().next());
    }

    @Test
    void shouldNotAddBearerTokenWhenRequestIsUnauthenticated() {
        var request = new RequestTemplate();

        new FeignBearerToken().forwardBearerToken().apply(request);

        assertNull(request.headers().get("Authorization"));
    }
}
