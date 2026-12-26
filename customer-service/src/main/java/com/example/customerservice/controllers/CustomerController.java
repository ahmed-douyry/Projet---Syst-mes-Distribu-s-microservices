package com.example.customerservice.controllers;
import com.example.customerservice.entities.Customer;import com.example.customerservice.kyc.*;import com.example.customerservice.services.CustomerService;
import jakarta.validation.Valid;import org.springframework.security.oauth2.jwt.Jwt;import org.springframework.security.core.annotation.AuthenticationPrincipal;import org.springframework.web.bind.annotation.*;import org.springframework.http.*;import java.util.*;
@RestController public class CustomerController {
 private final CustomerService legacy;private final ProfileService profiles;public CustomerController(CustomerService s,ProfileService p){legacy=s;profiles=p;}
 @GetMapping("/profile/me") public ProfileDtos.View me(@AuthenticationPrincipal Jwt jwt){return profiles.getOrCreate(jwt.getSubject(),jwt.getClaimAsString("given_name"),jwt.getClaimAsString("family_name"),jwt.getClaimAsString("email"));}
 @GetMapping("/profile/eligibility/{subject}") public ProfileDtos.Eligibility eligibility(@AuthenticationPrincipal Jwt jwt,@PathVariable String subject){if(jwt==null)throw new org.springframework.security.access.AccessDeniedException("Authentication required");boolean privileged=!Collections.disjoint(roles(jwt),Set.of("CONSEILLER","ADMIN"));if(!jwt.getSubject().equals(subject)&&!privileged)throw new org.springframework.security.access.AccessDeniedException("Subject mismatch");var p=profiles.mine(subject);return new ProfileDtos.Eligibility(p.firstName()!=null&&!p.firstName().isBlank()&&p.lastName()!=null&&!p.lastName().isBlank()&&p.email()!=null&&p.phoneNumber()!=null&&p.dateOfBirth()!=null&&p.address()!=null,p.kycStatus());}
 @PutMapping("/profile/me") public ProfileDtos.View update(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ProfileDtos.Update d){return profiles.update(jwt.getSubject(),d);}
 @PostMapping("/profile/me/kyc") public ProfileDtos.View submit(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ProfileDtos.SubmitKyc d){return profiles.submit(jwt.getSubject(),d);}
 @GetMapping("/kyc/pending") public List<ProfileDtos.View> pending(@AuthenticationPrincipal Jwt jwt){adviser(jwt);return profiles.pending();}
 @GetMapping("/kyc/recent") public List<ProfileDtos.View> recentKyc(@AuthenticationPrincipal Jwt jwt){adviser(jwt);return profiles.recent();}
 @GetMapping("/profile/me/kyc/history") public List<KycDecisionAudit> myKycHistory(@AuthenticationPrincipal Jwt jwt){ProfileDtos.View p=profiles.mine(jwt.getSubject());return profiles.history(jwt.getSubject(),p.id(),false);}
 @GetMapping("/customers/{id}/kyc/history") public List<KycDecisionAudit> kycHistory(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){adviser(jwt);return profiles.history(jwt.getSubject(),id,true);}
 @PostMapping("/customers/{id}/kyc/decision") public ProfileDtos.View decide(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody ProfileDtos.Decision d){adviser(jwt);return profiles.decide(jwt.getSubject(),id,d);}
 @GetMapping("/customers") public List<Customer> customers(@AuthenticationPrincipal Jwt jwt){adviser(jwt);return legacy.customerList();}
 @GetMapping("/customers/{id}") public Customer customer(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){adviser(jwt);return legacy.findCustomerById(id);}
 @GetMapping("/customers/by-subject/{subject}") public ProfileDtos.View customerBySubject(@AuthenticationPrincipal Jwt jwt,@PathVariable String subject){adviser(jwt);return profiles.bySubject(subject);}
 @GetMapping("/admin/outbox/failed") public List<CustomerOutboxEvent> failedKycEvents(@AuthenticationPrincipal Jwt jwt){admin(jwt);return profiles.failedEvents();}
 @PostMapping("/admin/outbox/{id}/retry") public CustomerOutboxEvent retryKycEvent(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){admin(jwt);return profiles.retryEvent(id);}
 @PostMapping("/customers") public ResponseEntity<?> createLegacy(){throw new org.springframework.web.server.ResponseStatusException(HttpStatus.GONE,"Create profiles through /profile/me");}
 private void adviser(Jwt jwt){Set<String> roles=roles(jwt);if(Collections.disjoint(roles,Set.of("CONSEILLER","ADMIN")))throw new org.springframework.security.access.AccessDeniedException("Advisor role required");}
 private void admin(Jwt jwt){if(!roles(jwt).contains("ADMIN"))throw new org.springframework.security.access.AccessDeniedException("Admin role required");}
 @SuppressWarnings("unchecked") private Set<String> roles(Jwt jwt){Object c=jwt.getClaim("realm_access");if(c instanceof Map<?,?> m&&m.get("roles") instanceof Collection<?> r)return r.stream().map(String::valueOf).collect(java.util.stream.Collectors.toSet());return Set.of();}
}
