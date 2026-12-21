package com.example.ebank_service.controllers;

import com.example.ebank_service.dto.OperationRequest;
import com.example.ebank_service.entities.Operation;
import com.example.ebank_service.services.OperationService;
import com.example.ebank_service.services.OperationSimulator;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class OperationRestController {

    private final OperationService operationService;
    private final OperationSimulator operationSimulator;

    public OperationRestController(OperationService operationService, OperationSimulator operationSimulator) {
        this.operationService = operationService;
        this.operationSimulator = operationSimulator;
    }

    @PostMapping("/bankaccounts/{id}/operations")
    @ResponseStatus(HttpStatus.CREATED)
    public Operation record(@PathVariable String id, @RequestBody OperationRequest request) {
        return operationService.record(id, request.type(), request.amount(), request.description());
    }

    @GetMapping("/bankaccounts/{id}/operations")
    public List<Operation> history(@PathVariable String id) {
        return operationService.history(id);
    }

    @PostMapping("/operations/simulate")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Operation> simulate(@RequestParam(defaultValue = "10") int count) {
        return operationSimulator.simulate(count);
    }
}
