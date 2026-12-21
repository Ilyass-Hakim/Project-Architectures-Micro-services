package org.emsi.Credit_Service.web;

import java.time.LocalDate;
import java.util.List;

import org.emsi.Credit_Service.dto.CreditRequestDTO;
import org.emsi.Credit_Service.dto.CreditResponseDTO;
import org.emsi.Credit_Service.dto.CreditStatsDTO;
import org.emsi.Credit_Service.dto.DecisionDTO;
import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.enums.CreditStatus;
import org.emsi.Credit_Service.service.CreditRequestService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/credits")
public class CreditRequestRestController {

    private final CreditRequestService creditRequestService;

    public CreditRequestRestController(CreditRequestService creditRequestService) {
        this.creditRequestService = creditRequestService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreditResponseDTO submit(@Valid @RequestBody CreditRequestDTO request) {
        return creditRequestService.submit(request, Channel.WEB);
    }

    @GetMapping
    public List<CreditResponseDTO> search(
            @RequestParam(required = false) CreditStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return creditRequestService.search(status, from, to);
    }

    @GetMapping("/stats")
    public CreditStatsDTO stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return creditRequestService.stats(from, to);
    }

    @GetMapping("/customer/{customerId}")
    public List<CreditResponseDTO> findByCustomer(@PathVariable Long customerId) {
        return creditRequestService.findByCustomer(customerId);
    }

    @GetMapping("/{reference}")
    public CreditResponseDTO findByReference(@PathVariable String reference) {
        return creditRequestService.findByReference(reference);
    }

    @PostMapping("/{reference}/decision")
    public CreditResponseDTO decide(@PathVariable String reference, @Valid @RequestBody DecisionDTO decision) {
        return creditRequestService.decide(reference, decision);
    }
}
