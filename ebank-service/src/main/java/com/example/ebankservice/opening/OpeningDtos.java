package com.example.ebankservice.opening;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;
public final class OpeningDtos {
 private OpeningDtos(){}
 public record Create(@NotNull AccountType type,@Pattern(regexp="MAD|EUR|USD") String currency){}
 public record Decision(@NotNull OpeningStatus status,@Size(max=1000) String reason){ @AssertTrue(message="Decision must be APPROVED or REJECTED") public boolean validStatus(){return status==OpeningStatus.APPROVED||status==OpeningStatus.REJECTED;} }
 public record View(UUID id,AccountType type,String currency,OpeningStatus status,String reason,String decidedBy,Instant createdAt,Instant decidedAt,String accountId,String accountNumber,String rib,String iban,String ownerSubject){}
}
