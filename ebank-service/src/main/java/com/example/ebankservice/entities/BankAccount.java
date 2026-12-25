package com.example.ebankservice.entities;

import com.example.ebankservice.models.Customer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Transient;
import lombok.*;
import tools.jackson.databind.DatabindException;

import java.util.Date;
import java.math.BigDecimal;
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankAccount {
    @Id
    private String id;
    private Date createdAt;
    private BigDecimal balance;
    private String type ;
    @Column(name = "customer_id")
    private Long customerID;
    @Column(name="owner_subject") private String ownerSubject;
    @Column(name="account_number",unique=true) private String accountNumber;
    private String rib;
    private String iban;
    private String currency;
    private String status;
    @Column(name="withdrawal_limit") private BigDecimal withdrawalLimit;
    @Column(name="transfer_limit") private BigDecimal transferLimit;
    @Column(name="overdraft_limit") private BigDecimal overdraftLimit;
    @Column(name="interest_rate") private BigDecimal interestRate;
    @Transient
    private Customer customer;

}
