package com.example.customerservice.repositories;

import com.example.customerservice.entities.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer,Long> {
 java.util.Optional<Customer> findByKeycloakSubject(String subject);
 java.util.List<Customer> findByKycStatusOrderByCreatedAtAsc(com.example.customerservice.kyc.KycStatus status);
}
