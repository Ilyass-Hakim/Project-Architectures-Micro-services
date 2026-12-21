package org.emsi.Credit_Service.web;

import java.time.LocalDate;
import java.util.List;

import org.emsi.Credit_Service.dto.CreditRequestDTO;
import org.emsi.Credit_Service.dto.CreditResponseDTO;
import org.emsi.Credit_Service.dto.CreditStatsDTO;
import org.emsi.Credit_Service.dto.DecisionDTO;
import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.enums.CreditStatus;
import org.emsi.Credit_Service.security.CustomerIdentityService;
import org.emsi.Credit_Service.service.CreditRequestService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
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
    private final CustomerIdentityService identityService;

    public CreditRequestRestController(CreditRequestService creditRequestService,
                                       CustomerIdentityService identityService) {
        this.creditRequestService = creditRequestService;
        this.identityService = identityService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreditResponseDTO submit(@Valid @RequestBody CreditRequestDTO request, JwtAuthenticationToken auth) {
        return creditRequestService.submit(identityService.customerId(auth.getToken()), request, Channel.WEB);
    }

    @GetMapping("/me")
    public List<CreditResponseDTO> myRequests(JwtAuthenticationToken auth) {
        return creditRequestService.findByCustomer(identityService.customerId(auth.getToken()));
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
    public CreditResponseDTO findByReference(@PathVariable String reference, JwtAuthenticationToken auth) {
        boolean advisor = auth.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADVISOR".equals(authority.getAuthority()));
        if (advisor) return creditRequestService.findByReference(reference);
        return creditRequestService.findByReferenceForCustomer(reference, identityService.customerId(auth.getToken()));
    }

    @PostMapping("/{reference}/decision")
    public CreditResponseDTO decide(@PathVariable String reference, @Valid @RequestBody DecisionDTO decision) {
        return creditRequestService.decide(reference, decision);
    }
}
