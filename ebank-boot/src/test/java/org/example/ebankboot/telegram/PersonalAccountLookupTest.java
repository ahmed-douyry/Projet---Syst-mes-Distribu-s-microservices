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
    void returnsOnlyAccountsForVerifiedEmail() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PersonalAccountLookup lookup = new PersonalAccountLookup(builder, "http://customer", "http://accounts");
        server.expect(requestTo("http://customer/customers"))
                .andRespond(withSuccess("[{\"id\":1,\"email\":\"client.demo@example.test\"},{\"id\":2,\"email\":\"client.autre@example.test\"}]", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://accounts/bankAccounts"))
                .andRespond(withSuccess("[{\"id\":\"A1\",\"customerID\":1,\"balance\":50.25},{\"id\":\"B2\",\"customerID\":2,\"balance\":9999}]", MediaType.APPLICATION_JSON));

        String answer = lookup.answer("client.demo@example.test");

        assertThat(answer).contains("A1", "50,25").doesNotContain("B2", "9999");
        server.verify();
    }

    @Test
    void neverLooksUpAccountsWithoutVerifiedEmail() {
        PersonalAccountLookup lookup = new PersonalAccountLookup(RestClient.builder(), "http://customer", "http://accounts");
        assertThat(lookup.answer(null)).contains("profil client");
        assertThat(lookup.isPersonalAccountsQuestion("la liste des comptes")).isTrue();
        assertThat(lookup.isPersonalAccountsQuestion("Consulter mon solde")).isTrue();
    }
}
