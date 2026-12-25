package org.example.ebankboot.telegram;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class VerifiedEmailResolverTest {
    private static final String USERINFO = "http://keycloak/userinfo";

    @Test
    void resolvesVerifiedEmailFromUserInfoWhenAccessTokenOmitsIt() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        VerifiedEmailResolver resolver = new VerifiedEmailResolver(builder, USERINFO);
        Jwt jwt = Jwt.withTokenValue("access-token").header("alg", "none").claim("sub", "client-1").build();
        server.expect(requestTo(USERINFO)).andExpect(header("Authorization", "Bearer access-token"))
                .andRespond(withSuccess("{\"sub\":\"client-1\",\"email\":\"client.demo@example.test\",\"email_verified\":true}", MediaType.APPLICATION_JSON));

        assertThat(resolver.resolve(jwt)).isEqualTo("client.demo@example.test");
        server.verify();
    }

    @Test
    void rejectsUserInfoForAnotherSubject() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        VerifiedEmailResolver resolver = new VerifiedEmailResolver(builder, USERINFO);
        Jwt jwt = Jwt.withTokenValue("access-token").header("alg", "none").claim("sub", "client-1").build();
        server.expect(requestTo(USERINFO))
                .andRespond(withSuccess("{\"sub\":\"client-2\",\"email\":\"client.demo@example.test\",\"email_verified\":true}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> resolver.resolve(jwt)).isInstanceOf(IllegalStateException.class);
        server.verify();
    }
}
