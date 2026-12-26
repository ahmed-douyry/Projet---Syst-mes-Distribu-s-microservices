package com.example.ebankservice.opening;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/account-requests")
public class OpeningController {
 private final OpeningService service; public OpeningController(OpeningService s){service=s;}
 @PostMapping public ResponseEntity<OpeningDtos.View> create(@AuthenticationPrincipal Jwt jwt,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody OpeningDtos.Create body){requireRole(jwt,"CLIENT");return ResponseEntity.status(HttpStatus.CREATED).body(service.create(jwt.getSubject(),key,body));}
 @GetMapping("/mine") public List<OpeningDtos.View> mine(@AuthenticationPrincipal Jwt jwt){requireRole(jwt,"CLIENT");return service.mine(jwt.getSubject());}
 @PostMapping("/{id}/cancel") public OpeningDtos.View cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){requireRole(jwt,"CLIENT");return service.cancel(jwt.getSubject(),id);}
 @GetMapping("/pending") public List<OpeningDtos.View> pending(@AuthenticationPrincipal Jwt jwt){requireAdvisor(jwt);return service.pending();}
 @GetMapping("/recent") public List<OpeningDtos.View> recent(@AuthenticationPrincipal Jwt jwt){requireAdvisor(jwt);return service.recent();}
 @GetMapping("/{id}/history") public List<AccountOpeningDecision> history(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){if(jwt==null||Collections.disjoint(roles(jwt),Set.of("CLIENT","CONSEILLER","ADMIN")))throw new org.springframework.security.access.AccessDeniedException("Role required");return service.history(id,jwt.getSubject(),roles(jwt).contains("CONSEILLER")||roles(jwt).contains("ADMIN"));}
 @GetMapping("/admin/{id}/history") public List<AccountOpeningDecision> adminHistory(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){if(jwt==null||!roles(jwt).contains("ADMIN"))throw new org.springframework.security.access.AccessDeniedException("Admin role required");return service.history(id,jwt.getSubject(),true);}
 @PostMapping("/{id}/decision") public OpeningDtos.View decide(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody OpeningDtos.Decision d){requireAdvisor(jwt);return service.decide(id,jwt.getSubject(),d);}
 public static void requireRole(Jwt jwt,String role){if(jwt==null||!roles(jwt).contains(role))throw new org.springframework.security.access.AccessDeniedException("Required role: "+role);}
 static void requireAdvisor(Jwt jwt){if(jwt==null||Collections.disjoint(roles(jwt),Set.of("CONSEILLER","ADMIN")))throw new org.springframework.security.access.AccessDeniedException("Advisor role required");}
 @SuppressWarnings("unchecked") public static Set<String> roles(Jwt jwt){Object c=jwt.getClaim("realm_access");if(c instanceof Map<?,?> m&&m.get("roles") instanceof Collection<?> r)return r.stream().map(String::valueOf).collect(java.util.stream.Collectors.toSet());return Set.of();}
}
