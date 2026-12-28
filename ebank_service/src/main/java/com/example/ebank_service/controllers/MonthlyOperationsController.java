package com.example.ebank_service.controllers;

import com.example.ebank_service.dto.MonthlyAccountOperations;
import com.example.ebank_service.services.MonthlyOperationsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read by the statement-service (Spring Batch ItemReader) to build the monthly statements. */
@RestController
public class MonthlyOperationsController {

    private final MonthlyOperationsService monthlyOperationsService;

    public MonthlyOperationsController(MonthlyOperationsService monthlyOperationsService) {
        this.monthlyOperationsService = monthlyOperationsService;
    }

    @GetMapping("/operations/monthly")
    public List<MonthlyAccountOperations> monthly(@RequestParam String month) {
        return monthlyOperationsService.forMonth(month);
    }
}
