package org.example.ebankboot.credit;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
@RestController
public class CreditController {
    private final CreditPolicy policy;
    private final CreditCalculator calculator;
    private final CreditService credits;
    private final CreditPdf pdf;
    public CreditController(CreditPolicy policy, CreditCalculator calculator, CreditService credits, CreditPdf pdf) {
        this.policy = policy; this.calculator = calculator; this.credits = credits; this.pdf = pdf;
    }
    @GetMapping("/api/credit/config")
    public CreditPolicy.Config config(@AuthenticationPrincipal Jwt jwt) { JwtRoles.require(jwt, "CLIENT"); return policy.config(); }
    @PostMapping("/api/credit/simulate")
    public CreditCalculator.Quote simulate(@AuthenticationPrincipal Jwt jwt, @RequestBody SimulationRequest request) {
        JwtRoles.require(jwt, "CLIENT"); return calculator.quote(request.amount(), request.durationMonths());
    }
    @PostMapping(value = "/api/credit/simulation.pdf", produces = "application/pdf")
    public org.springframework.http.ResponseEntity<byte[]> pdf(@AuthenticationPrincipal Jwt jwt, @RequestBody SimulationRequest request) {
        JwtRoles.require(jwt, "CLIENT");
        return org.springframework.http.ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=simulation-ebank.pdf")
                .body(pdf.create(calculator.quote(request.amount(), request.durationMonths())));
    }
    @PostMapping("/api/credit-applications")
    public CreditService.Application create(@AuthenticationPrincipal Jwt jwt, @RequestBody SimulationRequest request) {
        JwtRoles.require(jwt, "CLIENT"); return credits.create(jwt.getSubject(), request.amount(), request.durationMonths(), "ANGULAR");
    }
    @GetMapping("/api/credit-applications/mine")
    public List<CreditService.Application> mine(@AuthenticationPrincipal Jwt jwt) {
        JwtRoles.require(jwt, "CLIENT"); return credits.mine(jwt.getSubject());
    }
    @GetMapping("/api/credit-applications/mine/{reference}")
    public CreditService.Application mineDetail(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference) {
        JwtRoles.require(jwt, "CLIENT"); return credits.mineByReference(jwt.getSubject(), reference);
    }
    @GetMapping("/api/credit-applications")
    public List<CreditService.Application> advisorList(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        JwtRoles.require(jwt, "CONSEILLER"); return credits.all(from, to);
    }
    @PostMapping("/api/credit-applications/{reference}/decision")
    public CreditService.Application decide(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference, @RequestBody DecisionRequest request) {
        JwtRoles.require(jwt, "CONSEILLER"); return credits.decide(reference, request.decision(), request.reason());
    }
    public record SimulationRequest(BigDecimal amount, int durationMonths) { }
    public record DecisionRequest(String decision, String reason) { }
}
