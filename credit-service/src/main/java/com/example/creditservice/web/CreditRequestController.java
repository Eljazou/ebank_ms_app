package com.example.creditservice.web;

import com.example.creditservice.domain.Channel;
import com.example.creditservice.domain.CreditStatus;
import com.example.creditservice.security.KeycloakJwt;
import com.example.creditservice.service.CreditRequestService;
import com.example.creditservice.service.CreditStats;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/credits")
public class CreditRequestController {

    private final CreditRequestService service;

    public CreditRequestController(CreditRequestService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreditRequestDto submit(@RequestBody SubmitCreditRequest body, @AuthenticationPrincipal Jwt jwt) {
        return CreditRequestDto.from(service.submit(KeycloakJwt.owner(jwt), body.amount(), body.durationMonths(),
                Channel.ANGULAR));
    }

    @GetMapping("/mine")
    public List<CreditRequestDto> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.findMine(jwt.getSubject()).stream().map(CreditRequestDto::from).toList();
    }

    @GetMapping
    public List<CreditRequestDto> search(@RequestParam(required = false) CreditStatus status,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.search(status, from, to).stream().map(CreditRequestDto::from).toList();
    }

    @GetMapping("/stats")
    public CreditStats stats(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.stats(from, to);
    }

    @GetMapping("/{reference}")
    public CreditRequestDto get(@PathVariable String reference, @AuthenticationPrincipal Jwt jwt) {
        boolean advisor = KeycloakJwt.hasRole(jwt, "CONSEILLER");
        return CreditRequestDto.from(service.findVisible(reference, jwt.getSubject(), advisor));
    }

    @PostMapping("/{reference}/accept")
    public CreditRequestDto accept(@PathVariable String reference, @RequestBody DecisionRequest body,
                                   @AuthenticationPrincipal Jwt jwt) {
        return decide(reference, CreditStatus.ACCEPTEE, body, jwt);
    }

    @PostMapping("/{reference}/refuse")
    public CreditRequestDto refuse(@PathVariable String reference, @RequestBody DecisionRequest body,
                                   @AuthenticationPrincipal Jwt jwt) {
        return decide(reference, CreditStatus.REFUSEE, body, jwt);
    }

    private CreditRequestDto decide(String reference, CreditStatus decision, DecisionRequest body, Jwt jwt) {
        return CreditRequestDto.from(service.decide(reference, decision, body.reason(),
                KeycloakJwt.owner(jwt).username()));
    }
}
