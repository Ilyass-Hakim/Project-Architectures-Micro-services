package org.emsi.Statement_Service.web;

import java.time.YearMonth;
import java.util.List;

import org.emsi.Statement_Service.dto.GenerationResultDTO;
import org.emsi.Statement_Service.dto.StatementDTO;
import org.emsi.Statement_Service.service.StatementJobService;
import org.emsi.Statement_Service.security.CustomerIdentityService;
import org.emsi.Statement_Service.service.StatementQueryService;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/statements")
public class StatementRestController {

    private final StatementJobService jobService;
    private final StatementQueryService queryService;
    private final CustomerIdentityService identityService;

    public StatementRestController(StatementJobService jobService, StatementQueryService queryService,
                                   CustomerIdentityService identityService) {
        this.jobService = jobService;
        this.queryService = queryService;
        this.identityService = identityService;
    }

    @PostMapping("/generate")
    public GenerationResultDTO generate(@RequestParam(required = false) YearMonth period) {
        return jobService.generate(period == null ? YearMonth.now().minusMonths(1) : period);
    }

    @GetMapping
    public List<StatementDTO> findAll(@RequestParam(required = false) String period) {
        return queryService.findAll(period);
    }

    @GetMapping("/me")
    public List<StatementDTO> myStatements(@RequestParam(required = false) String period, JwtAuthenticationToken auth) {
        return queryService.findByCustomer(identityService.customerId(auth.getToken()), period);
    }

    @GetMapping("/customer/{customerId}")
    public List<StatementDTO> findByCustomer(@PathVariable Long customerId,
                                             @RequestParam(required = false) String period) {
        return queryService.findByCustomer(customerId, period);
    }

    @GetMapping("/{id}")
    public StatementDTO findById(@PathVariable Long id, JwtAuthenticationToken auth) {
        boolean advisor = auth.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADVISOR".equals(authority.getAuthority()));
        if (advisor) return queryService.findById(id);
        return queryService.findByIdForCustomer(id, identityService.customerId(auth.getToken()));
    }
}
