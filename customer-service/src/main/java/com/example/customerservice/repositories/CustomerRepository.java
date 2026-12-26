package com.example.customerservice.repositories;

import com.example.customerservice.entities.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer,Long> {
 java.util.Optional<Customer> findByKeycloakSubject(String subject);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select c from Customer c where c.keycloakSubject = :subject")
 java.util.Optional<Customer> findByKeycloakSubjectForUpdate(@Param("subject") String subject);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select c from Customer c where c.id = :id")
 java.util.Optional<Customer> findByIdForUpdate(@Param("id") Long id);
 java.util.List<Customer> findByKycStatusOrderByCreatedAtAsc(com.example.customerservice.kyc.KycStatus status);
 java.util.List<Customer> findTop200ByKycStatusOrderByCreatedAtAsc(com.example.customerservice.kyc.KycStatus status);
 java.util.List<Customer> findTop200ByOrderByUpdatedAtDesc();
}
