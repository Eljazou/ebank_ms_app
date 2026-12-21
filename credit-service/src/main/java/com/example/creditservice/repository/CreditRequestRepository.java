package com.example.creditservice.repository;

import com.example.creditservice.domain.CreditRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    Optional<CreditRequest> findByReference(String reference);

    boolean existsByReference(String reference);

    List<CreditRequest> findByOwnerIdOrderByCreatedAtDesc(String ownerId);

    List<CreditRequest> findByCreatedAtBetweenOrderByCreatedAtDesc(Instant from, Instant to);
}
