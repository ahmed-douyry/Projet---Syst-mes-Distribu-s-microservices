package com.example.ebankservice.controllers;

import com.example.ebankservice.entities.BankAccount;
import com.example.ebankservice.serivces.BankAccountService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.example.ebankservice.repositories.BankAccountRepository;
import com.example.ebankservice.opening.BankAccountAudit;
import com.example.ebankservice.opening.BankAccountAuditRepository;
import com.example.ebankservice.opening.BusinessRule;
import com.example.ebankservice.opening.BusinessRuleRepository;
import com.example.ebankservice.opening.OutboxEvent;
import com.example.ebankservice.opening.OutboxEventRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import java.nio.charset.StandardCharsets;

@RestController
public class BankAccountController {
    private BankAccountService bankAccountService ;
    private final BankAccountRepository accounts;
    private final BankAccountAuditRepository audit;
    private final OutboxEventRepository outbox;
    private final BusinessRuleRepository rules;

    public BankAccountController(BankAccountService bankAccountService, BankAccountRepository accounts, BankAccountAuditRepository audit, OutboxEventRepository outbox, BusinessRuleRepository rules) {
        this.bankAccountService = bankAccountService; this.accounts=accounts; this.audit=audit; this.outbox=outbox; this.rules=rules;
    }
    @GetMapping("/bankAccounts/mine") public List<BankAccount> mine(@AuthenticationPrincipal Jwt jwt){
        com.example.ebankservice.opening.OpeningController.requireRole(jwt,"CLIENT");
        return accounts.findByOwnerSubjectOrderByCreatedAtDesc(jwt.getSubject());
    }
    @GetMapping("/bankAccounts/mine/{id}") public BankAccount mineDetail(@AuthenticationPrincipal Jwt jwt,@PathVariable String id){
        com.example.ebankservice.opening.OpeningController.requireRole(jwt,"CLIENT");
        return accounts.findById(id).filter(a->jwt.getSubject().equals(a.getOwnerSubject())).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    @GetMapping(value="/bankAccounts/mine/{id}/rib.pdf",produces=MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> rib(@AuthenticationPrincipal Jwt jwt,@PathVariable String id){
        BankAccount a=mineDetail(jwt,id); if(a.getIban()==null||a.getRib()==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"RIB unavailable");
        String[] lines={"eBank - RIB FICTIF (DEMO)","IBAN: "+a.getIban(),"RIB: "+a.getRib(),"Compte: "+a.getAccountNumber(),"Ce document est fictif et inutilisable pour des paiements."};
        StringBuilder stream=new StringBuilder("BT /F1 12 Tf 50 760 Td ");for(int i=0;i<lines.length;i++){if(i>0)stream.append("0 -20 Td ");stream.append('(').append(lines[i].replace("\\","\\\\").replace("(","\\(").replace(")","\\)")).append(") Tj ");}stream.append("ET");
        String[] objects={"<< /Type /Catalog /Pages 2 0 R >>","<< /Type /Pages /Kids [3 0 R] /Count 1 >>","<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>","<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>","<< /Length "+stream.toString().getBytes(StandardCharsets.US_ASCII).length+" >>\nstream\n"+stream+"\nendstream"};
        StringBuilder pdf=new StringBuilder("%PDF-1.4\n");int[] offsets=new int[objects.length+1];for(int i=0;i<objects.length;i++){offsets[i+1]=pdf.toString().getBytes(StandardCharsets.US_ASCII).length;pdf.append(i+1).append(" 0 obj\n").append(objects[i]).append("\nendobj\n");}int xref=pdf.toString().getBytes(StandardCharsets.US_ASCII).length;pdf.append("xref\n0 6\n0000000000 65535 f \n");for(int i=1;i<offsets.length;i++)pdf.append(String.format("%010d 00000 n \n",offsets[i]));pdf.append("trailer << /Size 6 /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF");
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=ebank-rib-fictif.pdf").contentType(MediaType.APPLICATION_PDF).body(pdf.toString().getBytes(StandardCharsets.US_ASCII));
    }
    @GetMapping("/bankAccounts")
    public List<BankAccount> bankAccountList(@AuthenticationPrincipal Jwt jwt){
        advisor(jwt);
        return bankAccountService.bankAccountList();
    }
    @GetMapping("/bankAccounts/{id}")
    public BankAccount findBankAccountById(@PathVariable String id,@AuthenticationPrincipal Jwt jwt){
        advisor(jwt);
        return bankAccountService.findBankAccountById(id);
    }
    @PostMapping("/bankAccounts")
    public BankAccount saveBankAccount (@RequestBody BankAccount bankAccount){
        throw new ResponseStatusException(HttpStatus.GONE,"Direct account creation is disabled; use account opening requests");
    }
    public record StatusUpdate(@NotBlank String status, @Size(max=1000) String reason){}
    @Transactional
    @PatchMapping("/bankAccounts/{id}/status") public BankAccount setStatus(@AuthenticationPrincipal Jwt jwt,@PathVariable String id,@Valid @RequestBody StatusUpdate body,@RequestHeader(value="X-Correlation-ID",required=false) String correlationId){
        if(jwt==null||!com.example.ebankservice.opening.OpeningController.roles(jwt).contains("ADMIN"))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if(!java.util.Set.of("ACTIVE","SUSPENDED","BLOCKED","CLOSED").contains(body.status()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid status");
        BankAccount account=accounts.findByIdForUpdate(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));String old=account.getStatus();
        if("CLOSED".equals(old)&&!"CLOSED".equals(body.status()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Closed accounts cannot be reactivated");
        if(java.util.Objects.equals(old,body.status()))return account;
        account.setStatus(body.status());BankAccount saved=accounts.save(account);String correlation=correlationId==null||correlationId.isBlank()?java.util.UUID.randomUUID().toString():correlationId;
        audit.save(new BankAccountAudit(id,jwt.getSubject(),old==null||old.isBlank()?"UNKNOWN":old,body.status(),body.reason(),correlation));
        String event=switch(body.status()){case "ACTIVE"->"AccountActivated";case "SUSPENDED"->"AccountSuspended";case "BLOCKED"->"AccountBlocked";default->"AccountClosed";};
        outbox.save(new OutboxEvent(event,id,account.getOwnerSubject(),"{}"));return saved;
    }
    @GetMapping("/bankAccounts/admin/audit") public List<BankAccountAudit> audit(@AuthenticationPrincipal Jwt jwt){requireAdmin(jwt);return audit.findTop200ByOrderByCreatedAtDesc();}
    @GetMapping("/bankAccounts/admin/outbox/failed") public List<com.example.ebankservice.opening.OutboxEvent> failedEvents(@AuthenticationPrincipal Jwt jwt){requireAdmin(jwt);return outbox.findTop100ByAttemptsGreaterThanEqualAndPublishedAtIsNullOrderByCreatedAtDesc(12);}
    @Transactional @PostMapping("/bankAccounts/admin/outbox/{id}/retry") public com.example.ebankservice.opening.OutboxEvent retryEvent(@AuthenticationPrincipal Jwt jwt,@PathVariable java.util.UUID id){requireAdmin(jwt);var event=outbox.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));if(event.getPublishedAt()!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Published events cannot be retried");event.retryNow();return outbox.save(event);}
    @GetMapping("/bankAccounts/admin/rules") public List<BusinessRule> rules(@AuthenticationPrincipal Jwt jwt){requireAdmin(jwt);return rules.findAll();}
    public record RuleUpdate(@NotBlank @Size(max=100) String value){}
    @Transactional
    @PutMapping("/bankAccounts/admin/rules/{key}") public BusinessRule updateRule(@AuthenticationPrincipal Jwt jwt,@PathVariable String key,@Valid @RequestBody RuleUpdate update){
        requireAdmin(jwt);validateRule(key,update.value());BusinessRule rule=rules.findById(key).orElseGet(()->new BusinessRule(key,update.value(),jwt.getSubject()));rule.update(update.value(),jwt.getSubject());return rules.save(rule);
    }
    private void validateRule(String key,String value){try{switch(key){case "max-accounts-per-client"->{int n=Integer.parseInt(value);if(n<1||n>20)throw new IllegalArgumentException();}case "withdrawal-limit-mad","transfer-limit-mad"->{java.math.BigDecimal n=new java.math.BigDecimal(value);if(n.signum()<0||n.compareTo(new java.math.BigDecimal("10000000"))>0)throw new IllegalArgumentException();}case "savings-interest-rate"->{java.math.BigDecimal n=new java.math.BigDecimal(value);if(n.signum()<0||n.compareTo(new java.math.BigDecimal("20"))>0)throw new IllegalArgumentException();}default->throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Unknown business rule");}}catch(IllegalArgumentException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid rule value");}}
    private void requireAdmin(Jwt jwt){if(jwt==null||!com.example.ebankservice.opening.OpeningController.roles(jwt).contains("ADMIN"))throw new ResponseStatusException(HttpStatus.FORBIDDEN);}
    private void advisor(Jwt jwt){if(jwt==null||java.util.Collections.disjoint(com.example.ebankservice.opening.OpeningController.roles(jwt),java.util.Set.of("CONSEILLER","ADMIN")))throw new ResponseStatusException(HttpStatus.FORBIDDEN);}
}
