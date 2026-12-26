package com.example.ebankservice.repositories;

import com.example.ebankservice.entities.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;

public interface BankAccountRepository extends JpaRepository<BankAccount, String> {
    List<BankAccount> findByCustomerID(Long id);
    List<BankAccount> findByOwnerSubjectOrderByCreatedAtDesc(String subject);
    long countByOwnerSubject(String subject);
    boolean existsByAccountNumber(String number);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from BankAccount a where a.id = :id")
    java.util.Optional<BankAccount> findByIdForUpdate(@Param("id") String id);
}
