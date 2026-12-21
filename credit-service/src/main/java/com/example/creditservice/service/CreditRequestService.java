package com.example.creditservice.service;

import com.example.creditservice.domain.Channel;
import com.example.creditservice.domain.CreditRequest;
import com.example.creditservice.domain.CreditStatus;
import com.example.creditservice.domain.Owner;
import com.example.creditservice.repository.CreditRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

@Service
@Transactional
public class CreditRequestService {

    private static final Logger log = LoggerFactory.getLogger(CreditRequestService.class);

    private final CreditRequestRepository repository;
    private final ReferenceGenerator references;
    private final Clock clock;

    public CreditRequestService(CreditRequestRepository repository, ReferenceGenerator references, Clock clock) {
        this.repository = repository;
        this.references = references;
        this.clock = clock;
    }

    /** Point d'entrée unique des deux canaux : mêmes règles, identité toujours vérifiée en amont. */
    public CreditRequest submit(Owner owner, BigDecimal amount, Integer durationMonths, Channel channel) {
        CreditTerms.validate(amount, durationMonths);
        CreditRequest request = new CreditRequest(uniqueReference(), owner, amount, durationMonths,
                channel, clock.instant());
        CreditRequest saved = repository.save(request);
        log.info("Demande {} déposée par {} via {}", saved.getReference(), owner.username(), channel);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> findMine(String ownerId) {
        return repository.findByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    /** Un client ne voit que ses demandes ; un conseiller les voit toutes. */
    @Transactional(readOnly = true)
    public CreditRequest findVisible(String reference, String userId, boolean advisor) {
        CreditRequest request = findByReference(reference);
        if (!advisor && !request.isOwnedBy(userId)) {
            throw new AccessDeniedException("Cette demande ne vous appartient pas");
        }
        return request;
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> search(CreditStatus status, LocalDate from, LocalDate to) {
        return repository.findByCreatedAtBetweenOrderByCreatedAtDesc(start(from), end(to)).stream()
                .filter(r -> status == null || r.getStatus() == status)
                .toList();
    }

    public CreditRequest decide(String reference, CreditStatus decision, String reason, String advisor) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidRequestException("Le motif de la décision est obligatoire");
        }
        if (reason.length() > 500) {
            throw new InvalidRequestException("Le motif ne doit pas dépasser 500 caractères");
        }
        CreditRequest request = findByReference(reference);
        try {
            request.decide(decision, reason.trim(), advisor, clock.instant());
        } catch (IllegalStateException e) {
            throw new AlreadyDecidedException(e.getMessage());
        }
        log.info("Demande {} : {} par {}", reference, decision.label(), advisor);
        return request;
    }

    @Transactional(readOnly = true)
    public CreditStats stats(LocalDate from, LocalDate to) {
        List<CreditRequest> requests = repository.findByCreatedAtBetweenOrderByCreatedAtDesc(start(from), end(to));
        Map<Channel, Long> byChannel = new EnumMap<>(Channel.class);
        for (Channel channel : Channel.values()) {
            byChannel.put(channel, requests.stream().filter(r -> r.getChannel() == channel).count());
        }
        OptionalDouble averageHours = requests.stream()
                .filter(CreditRequest::isDecided)
                .mapToLong(r -> Duration.between(r.getCreatedAt(), r.getDecidedAt()).toSeconds())
                .average();
        return new CreditStats(
                count(requests, CreditStatus.EN_ATTENTE),
                count(requests, CreditStatus.ACCEPTEE),
                count(requests, CreditStatus.REFUSEE),
                requests.size(),
                averageHours.isPresent() ? round(averageHours.getAsDouble() / 3600) : null,
                byChannel);
    }

    private CreditRequest findByReference(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new NotFoundException("Demande " + reference + " introuvable"));
    }

    private String uniqueReference() {
        String reference;
        do {
            reference = references.next();
        } while (repository.existsByReference(reference));
        return reference;
    }

    private Instant start(LocalDate from) {
        return from == null ? Instant.EPOCH : from.atStartOfDay(zone()).toInstant();
    }

    private Instant end(LocalDate to) {
        return to == null ? Instant.parse("9999-12-31T23:59:59Z") : to.plusDays(1).atStartOfDay(zone()).toInstant();
    }

    private ZoneId zone() {
        return clock.getZone();
    }

    private static long count(List<CreditRequest> requests, CreditStatus status) {
        return requests.stream().filter(r -> r.getStatus() == status).count();
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
