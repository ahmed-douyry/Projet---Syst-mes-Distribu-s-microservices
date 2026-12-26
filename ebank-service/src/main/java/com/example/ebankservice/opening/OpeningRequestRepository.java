package com.example.ebankservice.opening;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface OpeningRequestRepository extends JpaRepository<OpeningRequest,UUID> {
 @Query(value="select pg_advisory_xact_lock(hashtext(:lockKey))",nativeQuery=true) Object lockIdempotency(@Param("lockKey") String lockKey);
 List<OpeningRequest> findByOwnerSubjectOrderByCreatedAtDesc(String owner);
 List<OpeningRequest> findTop200ByOrderByCreatedAtDesc();
 List<OpeningRequest> findTop200ByStatusOrderByCreatedAtAsc(OpeningStatus status);
 Optional<OpeningRequest> findByOwnerSubjectAndIdempotencyKey(String owner,String key);
 long countByOwnerSubjectAndStatus(String owner,OpeningStatus status);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from OpeningRequest r where r.id=:id") Optional<OpeningRequest> lockById(@Param("id") UUID id);
}
