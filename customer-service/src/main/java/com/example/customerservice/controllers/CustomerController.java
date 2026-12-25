package com.example.customerservice.controllers;
import com.example.customerservice.entities.Customer;import com.example.customerservice.kyc.*;import com.example.customerservice.services.CustomerService;
import jakarta.validation.Valid;import org.springframework.security.oauth2.jwt.Jwt;import org.springframework.security.core.annotation.AuthenticationPrincipal;import org.springframework.web.bind.annotation.*;import org.springframework.http.*;import java.util.*;
@RestController public class CustomerController {
 private final CustomerService legacy;private final ProfileService profiles;public CustomerController(CustomerService s,ProfileService p){legacy=s;profiles=p;}
 @GetMapping("/profile/me") public ProfileDtos.View me(@AuthenticationPrincipal Jwt jwt){return profiles.getOrCreate(jwt.getSubject(),jwt.getClaimAsString("given_name"),jwt.getClaimAsString("family_name"),jwt.getClaimAsString("email"));}
 @GetMapping("/profile/eligibility/{subject}") public ProfileDtos.Eligibility eligibility(@AuthenticationPrincipal Jwt jwt,@PathVariable String subject){if(!jwt.getSubject().equals(subject))throw new org.springframework.security.access.AccessDeniedException("Subject mismatch");var p=profiles.mine(subject);return new ProfileDtos.Eligibility(p.firstName()!=null&&!p.firstName().isBlank()&&p.lastName()!=null&&!p.lastName().isBlank()&&p.email()!=null&&p.phoneNumber()!=null&&p.dateOfBirth()!=null&&p.address()!=null,p.kycStatus());}
 @PutMapping("/profile/me") public ProfileDtos.View update(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ProfileDtos.Update d){return profiles.update(jwt.getSubject(),d);}
 @PostMapping("/profile/me/kyc") public ProfileDtos.View submit(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ProfileDtos.SubmitKyc d){return profiles.submit(jwt.getSubject(),d);}
 @GetMapping("/kyc/pending") public List<ProfileDtos.View> pending(@AuthenticationPrincipal Jwt jwt){adviser(jwt);return profiles.pending();}
 @PostMapping("/customers/{id}/kyc/decision") public ProfileDtos.View decide(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody ProfileDtos.Decision d){adviser(jwt);return profiles.decide(jwt.getSubject(),id,d);}
 @GetMapping("/customers") public List<Customer> customers(@AuthenticationPrincipal Jwt jwt){adviser(jwt);return legacy.customerList();}
 @GetMapping("/customers/{id}") public Customer customer(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){adviser(jwt);return legacy.findCustomerById(id);}
 @PostMapping("/customers") public ResponseEntity<?> createLegacy(){throw new org.springframework.web.server.ResponseStatusException(HttpStatus.GONE,"Create profiles through /profile/me");}
 private void adviser(Jwt jwt){Set<String> roles=roles(jwt);if(Collections.disjoint(roles,Set.of("CONSEILLER","ADMIN")))throw new org.springframework.security.access.AccessDeniedException("Advisor role required");}
 @SuppressWarnings("unchecked") private Set<String> roles(Jwt jwt){Object c=jwt.getClaim("realm_access");if(c instanceof Map<?,?> m&&m.get("roles") instanceof Collection<?> r)return r.stream().map(String::valueOf).collect(java.util.stream.Collectors.toSet());return Set.of();}
}
