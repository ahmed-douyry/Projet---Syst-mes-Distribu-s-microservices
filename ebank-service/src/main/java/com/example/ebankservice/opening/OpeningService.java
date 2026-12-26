package com.example.ebankservice.opening;

import com.example.ebankservice.entities.BankAccount;
import com.example.ebankservice.repositories.BankAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service public class OpeningService {
 private final OpeningRequestRepository requests; private final BankAccountRepository accounts;
 private final com.example.ebankservice.feign.CustomerRestClient customers;
 private final AccountOpeningDecisionRepository history;private final OutboxEventRepository outbox;private final BusinessRuleRepository rules;
 @Value("${ebank.accounts.max-per-client:5}") int maxAccounts;
 @Value("${ebank.accounts.withdrawal-limit:5000.00}") BigDecimal withdrawalLimit;
 @Value("${ebank.accounts.transfer-limit:20000.00}") BigDecimal transferLimit;
 @Value("${ebank.accounts.savings-interest-rate:2.00}") BigDecimal savingsRate;
 @Value("${ebank.accounts.postgres-advisory-lock:false}") boolean postgresAdvisoryLock;
 public OpeningService(OpeningRequestRepository r,BankAccountRepository a,com.example.ebankservice.feign.CustomerRestClient c,AccountOpeningDecisionRepository h,OutboxEventRepository o,BusinessRuleRepository businessRules){requests=r;accounts=a;customers=c;history=h;outbox=o;rules=businessRules;}
 @Transactional public OpeningDtos.View create(String owner,String key,OpeningDtos.Create input){
  requireText(owner,"Authentication subject missing");requireText(key,"Idempotency-Key required");if(key.length()>128)throw new IllegalArgumentException("Idempotency-Key too long");
  if(postgresAdvisoryLock)requests.lockIdempotency(owner+":"+key);
  var prior=requests.findByOwnerSubjectAndIdempotencyKey(owner,key);if(prior.isPresent())return view(prior.get(),null);
  var eligibility=customers.getEligibility(owner);if(!eligibility.complete()||!"VERIFIED".equals(eligibility.kycStatus()))throw new IllegalStateException("Complete profile and verified KYC are required");
  if(requests.countByOwnerSubjectAndStatus(owner,OpeningStatus.PENDING)>0)throw new IllegalStateException("A request is already pending");
  if(accounts.countByOwnerSubject(owner)>=maxAccounts())throw new IllegalStateException("Maximum account count reached");
  OpeningRequest request=requests.saveAndFlush(new OpeningRequest(owner,input.type(),input.currency()==null?"MAD":input.currency(),key));history.save(new AccountOpeningDecision(request.getId(),owner,"REQUEST","NONE","PENDING",null,request.getId().toString()));outbox.save(new OutboxEvent("AccountOpeningRequested",request.getId().toString(),owner,"{}"));return view(request,null);
 }
 @Transactional(readOnly=true) public List<OpeningDtos.View> mine(String owner){return requests.findByOwnerSubjectOrderByCreatedAtDesc(owner).stream().map(r->view(r,null)).toList();}
 @Transactional public OpeningDtos.View cancel(String owner,UUID id){var r=requests.lockById(id).orElseThrow(()->new NoSuchElementException("Request not found"));if(!r.getOwnerSubject().equals(owner))throw new NoSuchElementException("Request not found");if(r.getStatus()!=OpeningStatus.PENDING)throw new IllegalStateException("Only pending requests can be cancelled");String old=r.getStatus().name();r.decide(OpeningStatus.CANCELLED,null,owner);history.save(new AccountOpeningDecision(id,owner,"CANCEL",old,"CANCELLED",null,id.toString()));outbox.save(new OutboxEvent("AccountOpeningCancelled",id.toString(),owner,"{}"));return view(r,null);}
 @Transactional public OpeningDtos.View decide(UUID id,String actor,OpeningDtos.Decision d){var r=requests.lockById(id).orElseThrow(()->new NoSuchElementException("Request not found"));if(r.getStatus()!=OpeningStatus.PENDING)throw new IllegalStateException("Request already decided");if(d.status()==OpeningStatus.REJECTED&&(d.reason()==null||d.reason().isBlank()))throw new IllegalArgumentException("A refusal reason is required");String old=r.getStatus().name();BankAccount account=null;
  if(d.status()==OpeningStatus.APPROVED){var eligibility=customers.getEligibility(r.getOwnerSubject());if(!eligibility.complete()||!"VERIFIED".equals(eligibility.kycStatus()))throw new IllegalStateException("Profile or KYC is no longer eligible");if(accounts.countByOwnerSubject(r.getOwnerSubject())>=maxAccounts())throw new IllegalStateException("Maximum account count reached");var identifiers=FictitiousBankIdentifiers.generate();account=BankAccount.builder().id(UUID.randomUUID().toString()).ownerSubject(r.getOwnerSubject()).type(r.getAccountType().name()).balance(BigDecimal.ZERO).currency(r.getCurrency()).status(AccountStatus.ACTIVE.name()).createdAt(Date.from(Instant.now())).withdrawalLimit(ruleDecimal("withdrawal-limit-mad",withdrawalLimit)).transferLimit(ruleDecimal("transfer-limit-mad",transferLimit)).overdraftLimit(BigDecimal.ZERO).interestRate(r.getAccountType()==AccountType.SAVING_ACCOUNT?ruleDecimal("savings-interest-rate",savingsRate):BigDecimal.ZERO).accountNumber("DEMO-"+identifiers.rib()).rib(identifiers.rib()).iban(identifiers.iban()).build();accounts.save(account);}
  r.decide(d.status(),d.reason(),actor);history.save(new AccountOpeningDecision(id,actor,"DECISION",old,d.status().name(),d.reason(),id.toString()));String event=d.status()==OpeningStatus.APPROVED?"AccountOpeningApproved":"AccountOpeningRejected";outbox.save(new OutboxEvent(event,id.toString(),r.getOwnerSubject(),"{}"));if(account!=null){outbox.save(new OutboxEvent("BankAccountCreated",account.getId(),r.getOwnerSubject(),"{}"));outbox.save(new OutboxEvent("BankAccountActivated",account.getId(),r.getOwnerSubject(),"{}"));}return view(r,account);
 }
 @Transactional(readOnly=true) public List<AccountOpeningDecision> history(UUID id,String owner,boolean privileged){OpeningRequest r=requests.findById(id).orElseThrow(()->new NoSuchElementException("Request not found"));if(!privileged&&!r.getOwnerSubject().equals(owner))throw new NoSuchElementException("Request not found");return history.findByRequestIdOrderByCreatedAtAsc(id);}
 @Transactional(readOnly=true) public List<OpeningDtos.View> pending(){return requests.findTop200ByStatusOrderByCreatedAtAsc(OpeningStatus.PENDING).stream().map(x->view(x,null)).toList();}
 @Transactional(readOnly=true) public List<OpeningDtos.View> recent(){return requests.findTop200ByOrderByCreatedAtDesc().stream().map(x->view(x,null)).toList();}
 private String fictitiousNumber(){String n;do{n="DEMO-MA-"+UUID.randomUUID().toString().replace("-","").substring(0,20).toUpperCase(Locale.ROOT);}while(accounts.existsByAccountNumber(n));return n;}
 private long maxAccounts(){return rules.findById("max-accounts-per-client").map(rule->Long.parseLong(rule.getValue())).orElse((long)maxAccounts);}
 private BigDecimal ruleDecimal(String key,BigDecimal fallback){return rules.findById(key).map(rule->new BigDecimal(rule.getValue())).orElse(fallback);}
 private OpeningDtos.View view(OpeningRequest r,BankAccount a){return new OpeningDtos.View(r.getId(),r.getAccountType(),r.getCurrency(),r.getStatus(),r.getDecisionReason(),r.getDecidedBy(),r.getCreatedAt(),r.getDecidedAt(),a==null?null:a.getId(),a==null?null:a.getAccountNumber(),a==null?null:a.getRib(),a==null?null:a.getIban(),r.getOwnerSubject());}
 private void requireText(String s,String m){if(s==null||s.isBlank())throw new IllegalArgumentException(m);}
}
