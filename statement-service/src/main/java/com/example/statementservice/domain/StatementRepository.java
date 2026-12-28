package com.example.statementservice.domain;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StatementRepository extends JpaRepository<Statement, Long> {

    @EntityGraph(attributePaths = "lines")
    Optional<Statement> findByAccountIdAndPeriod(String accountId, String period);

    @EntityGraph(attributePaths = "lines")
    Optional<Statement> findWithLinesById(Long id);

    List<Statement> findByCustomerEmailIgnoreCaseOrderByPeriodDescAccountIdAsc(String email);

    List<Statement> findByPeriodOrderByAccountIdAsc(String period);

    List<Statement> findAllByOrderByPeriodDescAccountIdAsc();

    long countByPeriod(String period);
}
