package org.example.ebankboot.telegram;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TelegramConversationControllerTest {
    @Mock TelegramConversationService service;
    @InjectMocks TelegramConversationController controller;

    @Test
    void forwardsAuthenticatedSubjectToAccountLookup() {
        UUID id = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none")
                .claim("sub", "client-1").claim("email", "client.demo@example.test")
                .claim("email_verified", true).build();
        controller.send(jwt, new TelegramConversationController.SendRequest("Mon solde", id));
        verify(service).webMessage("client-1", "Mon solde", id, jwt);
    }

    @Test
    void doesNotUseUnverifiedEmailAsIdentityProof() {
        UUID id = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none")
                .claim("sub", "client-1").claim("email", "client.demo@example.test")
                .claim("email_verified", false).build();
        controller.send(jwt, new TelegramConversationController.SendRequest("Mon solde", id));
        verify(service).webMessage("client-1", "Mon solde", id, jwt);
    }
}
