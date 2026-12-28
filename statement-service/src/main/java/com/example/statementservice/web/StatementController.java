package com.example.statementservice.web;

import com.example.statementservice.batch.StatementJobRunner;
import com.example.statementservice.batch.StatementJobRunner.JobRunResult;
import com.example.statementservice.domain.Statement;
import com.example.statementservice.service.StatementQueryService;
import com.example.statementservice.web.StatementDtos.StatementDetail;
import com.example.statementservice.web.StatementDtos.StatementSummary;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/statements")
public class StatementController {

    private final StatementQueryService queries;
    private final StatementJobRunner jobRunner;
    private final StatementPdfRenderer pdfRenderer;

    public StatementController(StatementQueryService queries, StatementJobRunner jobRunner,
                               StatementPdfRenderer pdfRenderer) {
        this.queries = queries;
        this.jobRunner = jobRunner;
        this.pdfRenderer = pdfRenderer;
    }

    /** Client : relevés de ses propres comptes. */
    @GetMapping("/mine")
    public List<StatementSummary> mine(@AuthenticationPrincipal Jwt jwt) {
        return queries.mine(jwt).stream().map(StatementSummary::of).toList();
    }

    /** Bot (via l'outil MCP listMyStatements du credit-service) : relevés du client lié au chat Telegram. */
    @GetMapping("/customer")
    public List<StatementSummary> ofCustomer(@RequestParam String email) {
        return queries.ofCustomerEmail(email).stream().map(StatementSummary::of).toList();
    }

    /** Conseiller : tous les relevés, éventuellement pour un mois (AAAA-MM). */
    @GetMapping
    public List<StatementSummary> all(@RequestParam(required = false) String month) {
        if (month != null && !month.isBlank()) StatementJobRunner.parseMonth(month);
        return queries.all(month).stream().map(StatementSummary::of).toList();
    }

    @GetMapping("/{id}")
    public StatementDetail get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return StatementDetail.of(queries.get(id, jwt));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        Statement statement = queries.get(id, jwt);
        String filename = "releve-" + statement.getPeriod() + "-" + statement.getAccountId().substring(0,
                Math.min(8, statement.getAccountId().length())) + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(pdfRenderer.render(statement));
    }

    /** Conseiller : lance le job Spring Batch pour un mois (par défaut le mois précédent). */
    @PostMapping("/jobs")
    public JobRunResult run(@RequestParam(required = false) String month) {
        return jobRunner.run(month == null || month.isBlank() ? jobRunner.previousMonth() : StatementJobRunner.parseMonth(month));
    }
}
