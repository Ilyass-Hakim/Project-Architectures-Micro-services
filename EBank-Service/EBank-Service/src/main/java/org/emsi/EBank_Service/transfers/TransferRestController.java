package org.emsi.EBank_Service.transfers;

import java.util.List;
import java.util.regex.Pattern;

import org.emsi.EBank_Service.security.CustomerIdentityService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/transfers")
public class TransferRestController {

    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9-]{16,64}");

    private final TransferService transferService;
    private final CustomerIdentityService identityService;

    public TransferRestController(TransferService transferService, CustomerIdentityService identityService) {
        this.transferService = transferService;
        this.identityService = identityService;
    }

    @PostMapping
    public ResponseEntity<TransferResponseDTO> transfer(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                        @Valid @RequestBody TransferRequestDTO request,
                                                        JwtAuthenticationToken auth) {
        if (!KEY.matcher(idempotencyKey).matches())
            throw new TransferRejectedException("L'en-tête Idempotency-Key doit contenir de 16 à 64 caractères (lettres, chiffres, tirets).");
        Long customerId = identityService.customerId(auth.getToken());
        TransferService.Outcome outcome = transferService.transfer(request, idempotencyKey, customerId, auth.getName());
        return ResponseEntity.status(outcome.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(outcome.transfer());
    }

    @GetMapping("/me")
    public List<TransferResponseDTO> myTransfers(JwtAuthenticationToken auth) {
        return transferService.transfersOf(identityService.customerId(auth.getToken()));
    }

    @GetMapping("/limits")
    public TransferLimitsDTO limits(JwtAuthenticationToken auth) {
        return transferService.limits(identityService.customerId(auth.getToken()));
    }

    @GetMapping
    public List<TransferResponseDTO> allTransfers() {
        return transferService.allTransfers();
    }
}
