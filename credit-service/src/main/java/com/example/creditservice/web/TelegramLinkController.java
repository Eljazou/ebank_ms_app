package com.example.creditservice.web;

import com.example.creditservice.domain.LinkCode;
import com.example.creditservice.security.KeycloakJwt;
import com.example.creditservice.service.TelegramLinkService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/telegram")
public class TelegramLinkController {

    private final TelegramLinkService service;

    public TelegramLinkController(TelegramLinkService service) {
        this.service = service;
    }

    public record LinkCodeDto(String code, Instant expiresAt) {
    }

    public record LinkStatusDto(boolean linked, String chatId, Instant linkedAt) {
    }

    @PostMapping("/link-code")
    @ResponseStatus(HttpStatus.CREATED)
    public LinkCodeDto createCode(@AuthenticationPrincipal Jwt jwt) {
        LinkCode code = service.createCode(KeycloakJwt.owner(jwt));
        return new LinkCodeDto(code.getCode(), code.getExpiresAt());
    }

    @GetMapping("/link")
    public LinkStatusDto status(@AuthenticationPrincipal Jwt jwt) {
        return service.findByOwner(jwt.getSubject())
                .map(l -> new LinkStatusDto(true, l.getChatId(), l.getLinkedAt()))
                .orElse(new LinkStatusDto(false, null, null));
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@AuthenticationPrincipal Jwt jwt) {
        service.unlink(jwt.getSubject());
    }
}
