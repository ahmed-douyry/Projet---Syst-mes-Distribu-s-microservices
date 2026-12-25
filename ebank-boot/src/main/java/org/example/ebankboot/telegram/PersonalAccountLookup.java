package org.example.ebankboot.telegram;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class PersonalAccountLookup {
    private final RestClient rest;
    private final String customerUrl;
    private final String accountsUrl;

    public PersonalAccountLookup(RestClient.Builder builder,
            @Value("${ebank.internal.customer-url:http://localhost:8080}") String customerUrl,
            @Value("${ebank.internal.accounts-url:http://localhost:8081}") String accountsUrl) {
        this.rest = builder.build();
        this.customerUrl = customerUrl;
        this.accountsUrl = accountsUrl;
    }

    public boolean isPersonalAccountsQuestion(String text) {
        String normalized = java.text.Normalizer.normalize(text.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return normalized.matches("(?s).*(?:\\bsolde\\b|\\bmes? comptes?\\b|\\bliste des comptes\\b).*" );
    }

    public String answer(String verifiedEmail) {
        if (verifiedEmail == null || verifiedEmail.isBlank()) {
            return "Ce compte Keycloak ne dispose pas encore d’une identité bancaire vérifiée et associée à un profil client. Je ne peux afficher aucun solde pour ce compte. Les comptes de démonstration sont accessibles uniquement depuis leurs comptes Keycloak respectifs.";
        }
        List<Customer> customers = rest.get().uri(customerUrl + "/customers").retrieve()
                .body(new ParameterizedTypeReference<List<Customer>>() {});
        if (customers == null) return "Le service des profils bancaires est indisponible.";
        List<Customer> matches = customers.stream()
                .filter(customer -> customer.email() != null && customer.email().equalsIgnoreCase(verifiedEmail))
                .toList();
        if (matches.size() != 1) {
            return "Aucun profil bancaire unique n’est associé à votre identité connectée. Contactez un conseiller pour vérifier la liaison de votre profil.";
        }
        Long customerId = matches.getFirst().id();
        List<Account> accounts = rest.get().uri(accountsUrl + "/bankAccounts").retrieve()
                .body(new ParameterizedTypeReference<List<Account>>() {});
        if (accounts == null) return "Le service des comptes bancaires est indisponible.";
        List<Account> mine = accounts.stream().filter(account -> customerId.equals(account.customerID())).toList();
        if (mine.isEmpty()) return "Aucun compte bancaire n’est associé à votre profil connecté.";
        NumberFormat amount = NumberFormat.getNumberInstance(Locale.FRANCE);
        amount.setMinimumFractionDigits(2);
        amount.setMaximumFractionDigits(2);
        StringBuilder answer = new StringBuilder("Comptes associés à votre profil :\n");
        for (Account account : mine) {
            answer.append("- Compte ").append(account.id()).append(" : solde ")
                    .append(amount.format(account.balance())).append(" (devise non renseignée)\n");
        }
        return answer.toString().stripTrailing();
    }

    record Customer(Long id, String email) { }
    record Account(String id, Long customerID, double balance) { }
}
