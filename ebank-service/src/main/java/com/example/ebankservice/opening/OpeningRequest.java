package com.example.ebankservice.opening;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="account_opening_request", uniqueConstraints=@UniqueConstraint(name="uq_account_request_idempotency", columnNames={"owner_subject","idempotency_key"}))
public class OpeningRequest {
 @Id private UUID id;
 @Column(name="owner_subject",nullable=false,length=128) private String ownerSubject;
 @Enumerated(EnumType.STRING) @Column(name="account_type",nullable=false) private AccountType accountType;
 @Column(nullable=false,length=3) private String currency;
 @Enumerated(EnumType.STRING) @Column(nullable=false) private OpeningStatus status;
 @Column(name="decision_reason",length=1000) private String decisionReason;
 @Column(name="decided_by",length=128) private String decidedBy;
 @Column(name="created_at",nullable=false) private Instant createdAt;
 @Column(name="decided_at") private Instant decidedAt;
 @Column(name="idempotency_key",nullable=false,length=128) private String idempotencyKey;
 @Version private long version;
 protected OpeningRequest() {}
 public OpeningRequest(String owner, AccountType type, String currency, String key) { this.id=UUID.randomUUID();this.ownerSubject=owner;this.accountType=type;this.currency=currency;this.status=OpeningStatus.PENDING;this.idempotencyKey=key;this.createdAt=Instant.now(); }
 public UUID getId(){return id;} public String getOwnerSubject(){return ownerSubject;} public AccountType getAccountType(){return accountType;} public String getCurrency(){return currency;} public OpeningStatus getStatus(){return status;} public String getDecisionReason(){return decisionReason;} public String getDecidedBy(){return decidedBy;} public Instant getCreatedAt(){return createdAt;} public Instant getDecidedAt(){return decidedAt;} public String getIdempotencyKey(){return idempotencyKey;}
 public void decide(OpeningStatus status,String reason,String actor){this.status=status;this.decisionReason=reason;this.decidedBy=actor;this.decidedAt=Instant.now();}
}
