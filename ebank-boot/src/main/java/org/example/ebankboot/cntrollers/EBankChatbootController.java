package org.example.ebankboot.cntrollers;

import org.example.ebankboot.agents.EbankAIAgent;
import org.example.ebankboot.credit.JwtRoles;
import org.example.ebankboot.telegram.CustomerSelfService;
import org.example.ebankboot.telegram.PersonalAccountLookup;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

@RestController
public class EBankChatbootController {
    private final EbankAIAgent ebankAIAgent;
    private final PersonalAccountLookup accounts;
    private final CustomerSelfService selfService;

    public EBankChatbootController(EbankAIAgent ebankAIAgent, PersonalAccountLookup accounts,
            CustomerSelfService selfService) {
        this.ebankAIAgent = ebankAIAgent;
        this.accounts = accounts;
        this.selfService = selfService;
    }


    @GetMapping("/chat")
    public String chat(@RequestParam("query") String query, @AuthenticationPrincipal Jwt jwt) {
        boolean advisor = requireBankRole(jwt);
        String conversationId = "web:" + jwt.getSubject();
        if (isAccountMutationQuestion(query)) return accountMutationGuidance(jwt);
        if (isDirectoryQuestion(query)) {
            if (advisor || JwtRoles.has(jwt, "ADMIN")) return accounts.customerDirectory(jwt);
            return "La liste des clients n’est pas accessible depuis votre espace bancaire.";
        }
        if ((advisor || JwtRoles.has(jwt,"ADMIN")) && accounts.isPersonalAccountsQuestion(query)) return accounts.answerAccounts(jwt, true);
        if (!advisor && JwtRoles.has(jwt, "CLIENT")) {
            var answer = clientAnswer(query, jwt);
            if (answer.isPresent()) return answer.get();
        }
        return ebankAIAgent.chat(query, conversationId, advisor || JwtRoles.has(jwt, "ADMIN"));
    }
    @GetMapping(value = "/chatStream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@RequestParam("query") String query, @AuthenticationPrincipal Jwt jwt) {
        boolean advisor = requireBankRole(jwt);
        String conversationId = "web:" + jwt.getSubject();
        if (isAccountMutationQuestion(query)) return Flux.just(accountMutationGuidance(jwt));
        if (isDirectoryQuestion(query)) {
            if (advisor || JwtRoles.has(jwt, "ADMIN")) return Flux.just(accounts.customerDirectory(jwt));
            return Flux.just("La liste des clients n’est pas accessible depuis votre espace bancaire.");
        }
        if ((advisor || JwtRoles.has(jwt,"ADMIN")) && accounts.isPersonalAccountsQuestion(query)) return Flux.just(accounts.answerAccounts(jwt, true));
        if (!advisor && JwtRoles.has(jwt, "CLIENT")) {
            var answer = clientAnswer(query, jwt);
            if (answer.isPresent()) return Flux.just(answer.get());
        }
        return ebankAIAgent.chatStream(new Prompt(query), conversationId, advisor || JwtRoles.has(jwt, "ADMIN"));
    }

    private boolean requireBankRole(Jwt jwt) {
        boolean advisor = JwtRoles.has(jwt, "CONSEILLER");
        if (!advisor && !JwtRoles.has(jwt, "CLIENT") && !JwtRoles.has(jwt, "ADMIN")) throw new AccessDeniedException("Rôle bancaire requis.");
        return advisor;
    }

    private boolean isDirectoryQuestion(String query) {
        String normalized = Normalizer.normalize(query.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return normalized.matches("(?s).*(?:liste|lister|affich|montr|voir|consult|donne|combien|nombre|directory|list|show|display).*(?:clients|customers).*|.*(?:clients|customers).*(?:liste|lister|affich|montr|voir|consult|donne|combien|nombre|directory|list|show|display).*");
    }

    private boolean isAccountMutationQuestion(String query) {
        String normalized = Normalizer.normalize(query.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return normalized.matches("(?s).*(?:ajout|creer|creation|ouvr|supprim|effac|delete|remove|create|open|close|clotur).*(?:compte|account).*|.*(?:compte|account).*(?:ajout|creer|creation|ouvr|supprim|effac|delete|remove|create|open|close|clotur).*");
    }

    private String accountMutationGuidance(Jwt jwt) {
        if (JwtRoles.has(jwt, "CLIENT"))
            return "L’ouverture d’un compte se fait depuis « Mon profil » → « Ouvrir un compte ». La demande est validée par un conseiller. Pour clôturer un compte, contactez votre conseiller.";
        if (JwtRoles.has(jwt, "ADMIN"))
            return "La création directe d’un compte est désactivée : un client doit déposer une demande, puis un conseiller la valider. Pour suspendre, bloquer ou clôturer un compte existant, utilisez l’espace Administration → Comptes.";
        return "Les comptes sont créés après validation d’une demande d’ouverture dans l’espace Conseiller. La suppression directe n’est pas autorisée.";
    }

    private Optional<String> clientAnswer(String query, Jwt jwt) {
        String normalized = Normalizer.normalize(query.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        if (normalized.contains("liste des clients") || normalized.contains("tous les clients")
                || normalized.contains("autres clients"))
            return Optional.of("La liste des clients n’est pas accessible depuis votre espace bancaire.");
        if (accounts.isPersonalAccountsQuestion(query)) return Optional.of(accounts.answerAuthenticated(jwt));
        return selfService.answer(jwt.getSubject(), query);
    }
}
