package com.example.creditservice.service;

import com.example.creditservice.domain.LinkCode;
import com.example.creditservice.domain.Owner;
import com.example.creditservice.domain.TelegramLink;
import com.example.creditservice.repository.LinkCodeRepository;
import com.example.creditservice.repository.TelegramLinkRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Lien entre un chat Telegram et une identité E-Bank.
 * 1. Le client connecté dans Angular demande un code (valable 10 minutes, usage unique).
 * 2. Il envoie "/lier CODE" au bot ; le bot transmet le code et l'id du chat Telegram.
 * Ainsi seul le titulaire de la session Angular peut lier un chat, et le bot n'envoie jamais d'identité.
 */
@Service
@Transactional
public class TelegramLinkService {

    static final Duration CODE_VALIDITY = Duration.ofMinutes(10);

    private final LinkCodeRepository codes;
    private final TelegramLinkRepository links;
    private final ReferenceGenerator generator;
    private final Clock clock;

    public TelegramLinkService(LinkCodeRepository codes, TelegramLinkRepository links,
                               ReferenceGenerator generator, Clock clock) {
        this.codes = codes;
        this.links = links;
        this.generator = generator;
        this.clock = clock;
    }

    public LinkCode createCode(Owner owner) {
        codes.deleteByOwnerId(owner.id());
        codes.flush();
        return codes.save(new LinkCode(generator.linkCode(), owner, clock.instant().plus(CODE_VALIDITY)));
    }

    public TelegramLink link(String code, String chatId) {
        if (code == null || code.isBlank() || chatId == null || chatId.isBlank()) {
            throw new InvalidRequestException("Code de liaison et identifiant de chat obligatoires");
        }
        Instant now = clock.instant();
        LinkCode linkCode = codes.findById(code.trim().toUpperCase())
                .filter(c -> !c.isExpired(now))
                .orElseThrow(() -> new InvalidRequestException(
                        "Code de liaison invalide ou expiré. Générez-en un nouveau dans l'espace E-Bank."));
        codes.delete(linkCode);
        Owner owner = linkCode.getOwner();
        // un compte E-Bank = un seul chat, et un chat = un seul compte
        links.deleteByOwnerId(owner.id());
        links.flush();
        return links.save(new TelegramLink(chatId, owner, now));
    }

    @Transactional(readOnly = true)
    public Owner resolve(String chatId) {
        return links.findById(chatId)
                .map(TelegramLink::getOwner)
                .orElseThrow(() -> new NotFoundException(
                        "Ce chat Telegram n'est lié à aucun compte E-Bank. Liez-le depuis la page « Lier Telegram ».")); 
    }

    @Transactional(readOnly = true)
    public Optional<TelegramLink> findByOwner(String ownerId) {
        return links.findByOwnerId(ownerId);
    }

    public void unlink(String ownerId) {
        links.deleteByOwnerId(ownerId);
        codes.deleteByOwnerId(ownerId);
    }
}
