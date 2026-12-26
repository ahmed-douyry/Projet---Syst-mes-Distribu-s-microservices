package com.example.ebankservice.opening;import java.util.*;import org.springframework.data.jpa.repository.JpaRepository;
public interface AccountOpeningDecisionRepository extends JpaRepository<AccountOpeningDecision,UUID>{List<AccountOpeningDecision> findByRequestIdOrderByCreatedAtAsc(UUID requestId);}
