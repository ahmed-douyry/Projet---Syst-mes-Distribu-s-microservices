package org.example.ebankboot.telegram;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class VerifiedEmailResolver {
    private final RestClient rest;
    private final String userInfoUrl;

    public VerifiedEmailResolver(RestClient.Builder builder,
            @Value("${ebank.keycloak.userinfo-url:http://localhost:8181/realms/ebank/protocol/openid-connect/userinfo}") String userInfoUrl) {
        this.rest = builder.build();
        this.userInfoUrl = userInfoUrl;
    }

    public String resolve(Jwt jwt) {
        if (Boolean.TRUE.equals(jwt.getClaim("email_verified"))) {
            String email = jwt.getClaimAsString("email");
            if (email != null && !email.isBlank()) return email;
        }
        UserInfo info = rest.get().uri(userInfoUrl)
                .headers(headers -> headers.setBearerAuth(jwt.getTokenValue()))
                .retrieve().body(UserInfo.class);
        if (info == null || !jwt.getSubject().equals(info.sub())) {
            throw new IllegalStateException("L’identité Keycloak ne correspond pas à la session connectée.");
        }
        return Boolean.TRUE.equals(info.email_verified()) && info.email() != null && !info.email().isBlank()
                ? info.email() : null;
    }

    record UserInfo(String sub, String email, Boolean email_verified) { }
}
