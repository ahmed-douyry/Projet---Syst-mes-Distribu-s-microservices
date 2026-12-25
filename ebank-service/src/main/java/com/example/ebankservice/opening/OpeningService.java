package com.example.ebankservice.opening;

import com.example.ebankservice.entities.BankAccount;
import com.example.ebankservice.repositories.BankAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service public class OpeningService {
 private final OpeningRequestRepository requests; private final BankAccountRepository accounts;
 private final com.example.ebankservice.feign.CustomerRestClient customers;
 @Value("${ebank.accounts.max-per-client:5}") int maxAccounts;
 @Value("${ebank.accounts.withdrawal-limit:5000.00}") BigDecimal withdrawalLimit;
 @Value("${ebank.accounts.transfer-limit:20000.00}") BigDecimal transferLimit;
 @Value("${ebank.accounts.savings-interest-rate:2.00}") BigDecimal savingsRate;
 public OpeningService(OpeningRequestRepository r,BankAccountRepository a,com.example.ebankservice.feign.CustomerRestClient c){requests=r;accounts=a;customers=c;}
 @Transactional public OpeningDtos.View create(String owner,String key,OpeningDtos.Create input){
  requireText(owner,"Authentication subject missing");requireText(key,"Idempotency-Key required");if(key.length()>128)throw new IllegalArgumentException("Idempotency-Key too long");
  var prior=requests.findByOwnerSubjectAndIdempotencyKey(owner,key);if(prior.isPresent())return view(prior.get(),null);
  var eligibility=customers.getEligibility(owner);if(!eligibility.complete()||!"VERIFIED".equals(eligibility.kycStatus()))throw new IllegalStateException("Complete profile and verified KYC are required");
  if(requests.countByOwnerSubjectAndStatus(owner,OpeningStatus.PENDING)>0)throw new IllegalStateException("A request is already pending");
  if(accounts.countByOwnerSubject(owner)>=maxAccounts)throw new IllegalStateException("Maximum account count reached");
  try{return view(requests.saveAndFlush(new OpeningRequest(owner,input.type(),input.currency()==null?"MAD":input.currency(),key)),null);}catch(DataIntegrityViolationException e){return view(requests.findByOwnerSubjectAndIdempotencyKey(owner,key).orElseThrow(()->e),null);}
 }
 @Transactional(readOnly=true) public List<OpeningDtos.View> mine(String owner){return requests.findByOwnerSubjectOrderByCreatedAtDesc(owner).stream().map(r->view(r,null)).toList();}
 @Transactional public OpeningDtos.View cancel(String owner,UUID id){var r=requests.lockById(id).orElseThrow(()->new NoSuchElementException("Request not found"));if(!r.getOwnerSubject().equals(owner))throw new NoSuchElementException("Request not found");if(r.getStatus()!=OpeningStatus.PENDING)throw new IllegalStateException("Only pending requests can be cancelled");r.decide(OpeningStatus.CANCELLED,null,owner);return view(r,null);}
 @Transactional public OpeningDtos.View decide(UUID id,String actor,OpeningDtos.Decision d){var r=requests.lockById(id).orElseThrow(()->new NoSuchElementException("Request not found"));if(r.getStatus()!=OpeningStatus.PENDING)throw new IllegalStateException("Request already decided");if(d.status()==OpeningStatus.REJECTED&&(d.reason()==null||d.reason().isBlank()))throw new IllegalArgumentException("A refusal reason is required");BankAccount account=null;
  if(d.status()==OpeningStatus.APPROVED){var eligibility=customers.getEligibility(r.getOwnerSubject());if(!eligibility.complete()||!"VERIFIED".equals(eligibility.kycStatus()))throw new IllegalStateException("Profile or KYC is no longer eligible");if(accounts.countByOwnerSubject(r.getOwnerSubject())>=maxAccounts)throw new IllegalStateException("Maximum account count reached");var identifiers=FictitiousBankIdentifiers.generate();account=BankAccount.builder().id(UUID.randomUUID().toString()).ownerSubject(r.getOwnerSubject()).type(r.getAccountType().name()).balance(BigDecimal.ZERO).currency(r.getCurrency()).status(AccountStatus.ACTIVE.name()).createdAt(Date.from(Instant.now())).withdrawalLimit(withdrawalLimit).transferLimit(transferLimit).overdraftLimit(BigDecimal.ZERO).interestRate(r.getAccountType()==AccountType.SAVING_ACCOUNT?savingsRate:BigDecimal.ZERO).accountNumber("DEMO-"+identifiers.rib()).rib(identifiers.rib()).iban(identifiers.iban()).build();accounts.save(account);}
  r.decide(d.status(),d.reason(),actor);return view(r,account);
 }
 @Transactional(readOnly=true) public List<OpeningDtos.View> pending(){return requests.findAll().stream().filter(x->x.getStatus()==OpeningStatus.PENDING).map(x->view(x,null)).toList();}
 private String fictitiousNumber(){String n;do{n="DEMO-MA-"+UUID.randomUUID().toString().replace("-","").substring(0,20).toUpperCase(Locale.ROOT);}while(accounts.existsByAccountNumber(n));return n;}
 private OpeningDtos.View view(OpeningRequest r,BankAccount a){return new OpeningDtos.View(r.getId(),r.getAccountType(),r.getCurrency(),r.getStatus(),r.getDecisionReason(),r.getDecidedBy(),r.getCreatedAt(),r.getDecidedAt(),a==null?null:a.getId(),a==null?null:a.getAccountNumber(),a==null?null:a.getRib(),a==null?null:a.getIban());}
 private void requireText(String s,String m){if(s==null||s.isBlank())throw new IllegalArgumentException(m);}
}
