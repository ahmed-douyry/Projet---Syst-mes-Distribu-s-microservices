package org.example.ebankboot.telegram;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PersonalAccountLookupTest {
    @Test
    void returnsOnlyAccountsForAuthenticatedSubject() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PersonalAccountLookup lookup = new PersonalAccountLookup(builder, "http://customer", "http://accounts");
        server.expect(requestTo("http://accounts/bankAccounts/mine"))
                .andRespond(withSuccess("[{\"ownerSubject\":\"client-1\",\"type\":\"CURRENT_ACCOUNT\",\"accountNumber\":\"12345678\",\"balance\":50.25,\"currency\":\"MAD\",\"status\":\"ACTIVE\"}]", MediaType.APPLICATION_JSON));
        var jwt = org.springframework.security.oauth2.jwt.Jwt.withTokenValue("test").header("alg", "none").claim("sub", "client-1").build();

        String answer = lookup.answerAuthenticated(jwt);

        assertThat(answer).contains("5678", "50,25").doesNotContain("12345678");
        server.verify();
    }

    @Test
    void rejectsAccountsForAnotherSubject() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PersonalAccountLookup lookup = new PersonalAccountLookup(builder, "http://customer", "http://accounts");
        server.expect(requestTo("http://accounts/bankAccounts/mine"))
                .andRespond(withSuccess("[{\"ownerSubject\":\"client-2\",\"type\":\"CURRENT_ACCOUNT\",\"accountNumber\":\"12345678\",\"balance\":9999}]", MediaType.APPLICATION_JSON));
        var jwt = org.springframework.security.oauth2.jwt.Jwt.withTokenValue("test").header("alg", "none").claim("sub", "client-1").build();
        assertThat(lookup.answerAuthenticated(jwt)).contains("Accès aux comptes refusé").doesNotContain("9999");
    }

    @Test
    void recognizesAccountQuestions() {
        PersonalAccountLookup lookup = new PersonalAccountLookup(RestClient.builder(), "http://customer", "http://accounts");
        assertThat(lookup.isPersonalAccountsQuestion("la liste des comptes")).isTrue();
        assertThat(lookup.isPersonalAccountsQuestion("liste de compte")).isTrue();
        assertThat(lookup.isPersonalAccountsQuestion("liste de mes comptes")).isTrue();
        assertThat(lookup.isPersonalAccountsQuestion("Consulter mon solde")).isTrue();
    }
}
