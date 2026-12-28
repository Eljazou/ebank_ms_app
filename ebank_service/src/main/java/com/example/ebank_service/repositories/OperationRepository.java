package com.example.ebank_service.repositories;

import com.example.ebank_service.entities.Operation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface OperationRepository extends JpaRepository<Operation, String> {
    List<Operation> findByAccountIdOrderByOccurredAtDesc(String accountId);

    /** Every operation recorded since {@code from} (used by the monthly statements). */
    List<Operation> findByOccurredAtGreaterThanEqualOrderByOccurredAtAsc(Instant from);
}
