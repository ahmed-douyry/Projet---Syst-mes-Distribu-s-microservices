package com.example.customerservice.kyc;
import jakarta.validation.constraints.*;
import java.time.*;
public final class ProfileDtos {
 private ProfileDtos(){}
 public record Update(@NotBlank @Size(max=120) String firstName,@NotBlank @Size(max=120) String lastName,@Email @Size(max=254) String email,@Pattern(regexp="^$|^[+0-9 ()-]{7,32}$") String phoneNumber,LocalDate dateOfBirth,@Size(max=500) String address){}
 public record SubmitKyc(@NotBlank String identityDocumentType,@NotBlank @Size(max=128) String identityDocumentNumber){}
 public record Decision(@NotNull KycStatus status,@Size(max=1000) String reason){@AssertTrue public boolean valid(){return status==KycStatus.VERIFIED||status==KycStatus.REJECTED;}}
 public record View(Long id,String keycloakSubject,String firstName,String lastName,String email,String phoneNumber,LocalDate dateOfBirth,String address,String identityDocumentType,KycStatus kycStatus,Instant kycVerifiedAt,Instant createdAt,Instant updatedAt){}
 public record Eligibility(boolean complete,KycStatus kycStatus){}
}
