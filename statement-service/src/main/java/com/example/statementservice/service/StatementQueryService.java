package com.example.statementservice.service;

import com.example.statementservice.domain.Statement;
import com.example.statementservice.domain.StatementRepository;
import com.example.statementservice.security.KeycloakJwt;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Consultation des relevés : un client ne voit que les relevés de ses propres comptes. */
@Service
public class StatementQueryService {

    private final StatementRepository repository;

    public StatementQueryService(StatementRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Statement> mine(Jwt jwt) {
        String email = KeycloakJwt.verifiedEmail(jwt);
        return email == null ? List.of() : repository.findByCustomerEmailIgnoreCaseOrderByPeriodDescAccountIdAsc(email);
    }

    @Transactional(readOnly = true)
    public List<Statement> ofCustomerEmail(String email) {
        return email == null || email.isBlank() ? List.of()
                : repository.findByCustomerEmailIgnoreCaseOrderByPeriodDescAccountIdAsc(email);
    }

    @Transactional(readOnly = true)
    public List<Statement> all(String month) {
        return month == null || month.isBlank()
                ? repository.findAllByOrderByPeriodDescAccountIdAsc()
                : repository.findByPeriodOrderByAccountIdAsc(month);
    }

    /** Relevé complet (avec ses lignes), accessible au conseiller ou au client propriétaire du compte. */
    @Transactional(readOnly = true)
    public Statement get(Long id, Jwt jwt) {
        Statement statement = repository.findWithLinesById(id)
                .orElseThrow(() -> new StatementNotFoundException(id));
        if (!KeycloakJwt.hasRole(jwt, "CONSEILLER")) {
            String email = KeycloakJwt.verifiedEmail(jwt);
            if (email == null || !email.equalsIgnoreCase(statement.getCustomerEmail())) {
                throw new AccessDeniedException("Ce relevé ne concerne pas l'un de vos comptes");
            }
        }
        statement.getLines().size();
        return statement;
    }

    public static class StatementNotFoundException extends RuntimeException {
        public StatementNotFoundException(Long id) {
            super("Relevé introuvable : " + id);
        }
    }
}
