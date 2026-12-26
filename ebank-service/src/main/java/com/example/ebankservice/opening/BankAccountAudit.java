package com.example.ebankservice.opening;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bank_account_audit")
public class BankAccountAudit {
    @Id private UUID id;
    @Column(name = "account_id", nullable = false) private String accountId;
    @Column(name = "actor_subject", nullable = false) private String actorSubject;
    @Column(nullable = false) private String action;
    @Column(name = "old_status", nullable = false) private String oldStatus;
    @Column(name = "new_status", nullable = false) private String newStatus;
    @Column(length = 1000) private String reason;
    @Column(name = "correlation_id", nullable = false) private String correlationId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected BankAccountAudit() { }
    public BankAccountAudit(String accountId, String actorSubject, String oldStatus, String newStatus, String reason, String correlationId) {
        this.id = UUID.randomUUID(); this.accountId = accountId; this.actorSubject = actorSubject;
        this.action = "STATUS_CHANGED"; this.oldStatus = oldStatus; this.newStatus = newStatus;
        this.reason = reason; this.correlationId = correlationId; this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public String getAccountId() { return accountId; }
    public String getActorSubject() { return actorSubject; }
    public String getAction() { return action; }
    public String getOldStatus() { return oldStatus; }
    public String getNewStatus() { return newStatus; }
    public String getReason() { return reason; }
    public String getCorrelationId() { return correlationId; }
    public Instant getCreatedAt() { return createdAt; }
}
