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
        if (text == null || text.isBlank()) return false;
        String normalized = java.text.Normalizer.normalize(text.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return normalized.matches("(?s).*(?:\\bsolde\\b|\\bmes? comptes?\\b|\\b(?:afficher|voir|consulter|montrer|donner|compter|combien)\\s+(?:(?:la|le|les|des|de|mes|mon)\\s+){0,3}comptes?\\b|\\bliste\\s+(?:(?:de|des|mes|mon)\\s+){0,2}comptes?\\b).*" );
    }

    public String answerAuthenticated(org.springframework.security.oauth2.jwt.Jwt jwt) {
        return answerAccounts(jwt, false);
    }
    public String answerAccounts(org.springframework.security.oauth2.jwt.Jwt jwt, boolean supervision) {
        if (supervision && !org.example.ebankboot.credit.JwtRoles.has(jwt,"ADMIN") && !org.example.ebankboot.credit.JwtRoles.has(jwt,"CONSEILLER")) return "Accès aux comptes refusé.";
        if (jwt == null || jwt.getExpiresAt() != null && jwt.getExpiresAt().isBefore(java.time.Instant.now()))
            return "Votre session a expiré. Veuillez vous reconnecter.";
        try {
            List<OwnedAccount> mine = rest.get().uri(accountsUrl + (supervision ? "/bankAccounts" : "/bankAccounts/mine"))
                    .headers(headers -> headers.setBearerAuth(jwt.getTokenValue()))
                    .retrieve().body(new ParameterizedTypeReference<List<OwnedAccount>>() {});
            if (mine == null) return "Le service des comptes est temporairement indisponible. Réessayez plus tard.";
            if (!supervision && mine.stream().anyMatch(account -> !jwt.getSubject().equals(account.ownerSubject())))
                return "Accès aux comptes refusé.";
            if (mine.isEmpty()) return "Aucun compte bancaire n’est associé à votre profil connecté.";
            NumberFormat amount = NumberFormat.getNumberInstance(Locale.FRANCE);
            amount.setMinimumFractionDigits(2);
            amount.setMaximumFractionDigits(2);
            StringBuilder result = new StringBuilder("Vos comptes bancaires :\n");
            for (OwnedAccount account : mine) {
                String number = account.accountNumber();
                String masked = number == null ? "Non renseigné" : "••••" + number.substring(Math.max(0, number.length()-4));
                result.append("- ").append(account.type()).append(" · ").append(masked)
                    .append(" · Solde : ").append(account.balance() == null ? "indisponible" : amount.format(account.balance()))
                    .append(" ").append(account.currency() == null ? "" : account.currency())
                    .append(" · ").append(account.status()).append("\n");
            }
            return result.toString().stripTrailing();
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            if (e.getStatusCode().value() == 401) return "Votre session a expiré. Veuillez vous reconnecter.";
            if (e.getStatusCode().value() == 403) return "Accès aux comptes refusé.";
            return "Le service des comptes est temporairement indisponible. Réessayez plus tard.";
        } catch (org.springframework.web.client.RestClientException e) {
            return "Le service des comptes est temporairement indisponible. Réessayez plus tard.";
        }
    }

    record OwnedAccount(String ownerSubject, String type, String accountNumber,
            java.math.BigDecimal balance, String currency, String status) { }

    public String customerDirectory(org.springframework.security.oauth2.jwt.Jwt jwt) {
        try {
            List<DirectoryCustomer> rows = rest.get().uri(customerUrl + "/customers")
                    .headers(headers -> headers.setBearerAuth(jwt.getTokenValue()))
                    .retrieve().body(new ParameterizedTypeReference<List<DirectoryCustomer>>() {});
            if (rows == null || rows.isEmpty()) return "Aucun client n’est enregistré.";
            StringBuilder out = new StringBuilder("Clients enregistrés (" + rows.size() + ") :\n");
            for (DirectoryCustomer row : rows) out.append("- ").append(row.id()).append(" · ")
                    .append(row.firstName()).append(" ").append(row.lastName()).append(" · ")
                    .append(row.email()).append(" · KYC : ").append(row.kycStatus()).append("\n");
            return out.toString().stripTrailing();
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            if (e.getStatusCode().value() == 401) return "Votre session a expiré. Veuillez vous reconnecter.";
            if (e.getStatusCode().value() == 403) return "Accès à la liste des clients refusé.";
            return "Le service clients est temporairement indisponible.";
        } catch (org.springframework.web.client.RestClientException e) {
            return "Le service clients est temporairement indisponible.";
        }
    }
    record DirectoryCustomer(Long id, String firstName, String lastName, String email, Object kycStatus) { }

}
