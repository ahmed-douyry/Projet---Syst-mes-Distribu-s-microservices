package com.example.ebankservice.opening;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankAccountAuditRepository extends JpaRepository<BankAccountAudit, UUID> {
    List<BankAccountAudit> findTop200ByOrderByCreatedAtDesc();
}
