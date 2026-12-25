package com.example.ebankservice.opening;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface OpeningRequestRepository extends JpaRepository<OpeningRequest,UUID> {
 List<OpeningRequest> findByOwnerSubjectOrderByCreatedAtDesc(String owner);
 Optional<OpeningRequest> findByOwnerSubjectAndIdempotencyKey(String owner,String key);
 long countByOwnerSubjectAndStatus(String owner,OpeningStatus status);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from OpeningRequest r where r.id=:id") Optional<OpeningRequest> lockById(@Param("id") UUID id);
}
