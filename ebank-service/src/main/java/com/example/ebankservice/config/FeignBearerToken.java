package com.example.ebankservice.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Configuration
@Profile({"prod", "development"})
public class FeignBearerToken {
    @Bean
    RequestInterceptor forwardBearerToken() {
        return request -> {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwt) {
                request.header("Authorization", "Bearer " + jwt.getToken().getTokenValue());
            }
        };
    }
}
