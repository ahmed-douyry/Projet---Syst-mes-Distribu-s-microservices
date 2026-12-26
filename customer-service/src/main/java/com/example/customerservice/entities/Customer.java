package com.example.customerservice.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.persistence.*;
import java.time.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.example.customerservice.kyc.KycStatus;
@Entity
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class Customer {
    @Id @GeneratedValue
    private Long id;
    @Column(name="keycloak_subject",unique=true,length=128) private String keycloakSubject;
    @Column(name="first_name",length=120) private String firstName;
    @Column(name="last_name",length=120) private String lastName;
    @Column(length=254) private String email;
    @Column(name="phone_number",length=32) private String phoneNumber;
    private LocalDate dateOfBirth;
    @Column(length=500) private String address;
    @Column(name="identity_document_type",length=32) private String identityDocumentType;
    @JsonIgnore @Column(name="identity_document_number",length=128) private String identityDocumentNumber;
    @Builder.Default @Enumerated(EnumType.STRING) @Column(name="kyc_status",nullable=false,length=16) private KycStatus kycStatus=KycStatus.NOT_STARTED;
    @Column(name="kyc_verified_at") private Instant kycVerifiedAt;
    @Builder.Default @Column(name="created_at",nullable=false) private Instant createdAt=Instant.now();
    @Builder.Default @Column(name="updated_at",nullable=false) private Instant updatedAt=Instant.now();
    @Version private long version;
    @PrePersist void onCreate(){if(createdAt==null)createdAt=Instant.now();if(updatedAt==null)updatedAt=createdAt;if(kycStatus==null)kycStatus=KycStatus.NOT_STARTED;}
    @PreUpdate void onUpdate(){updatedAt=Instant.now();}
}
