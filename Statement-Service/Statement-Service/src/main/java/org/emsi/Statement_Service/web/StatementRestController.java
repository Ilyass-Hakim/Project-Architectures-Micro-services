package org.emsi.Statement_Service.web;

import java.time.YearMonth;
import java.util.List;

import org.emsi.Statement_Service.dto.GenerationResultDTO;
import org.emsi.Statement_Service.dto.StatementDTO;
import org.emsi.Statement_Service.service.StatementJobService;
import org.emsi.Statement_Service.service.StatementPdfService;
import org.emsi.Statement_Service.security.CustomerIdentityService;
import org.emsi.Statement_Service.service.StatementQueryService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
    private final StatementPdfService pdfService;

    public StatementRestController(StatementJobService jobService, StatementQueryService queryService,
                                   CustomerIdentityService identityService, StatementPdfService pdfService) {
        this.jobService = jobService;
        this.queryService = queryService;
        this.identityService = identityService;
        this.pdfService = pdfService;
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

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> download(@PathVariable Long id, JwtAuthenticationToken auth) {
        StatementDTO statement = findById(id, auth);
        String account = statement.accountId().replace("-", "").toLowerCase();
        String filename = "releve-%s-%s.pdf".formatted(statement.period(), account.substring(0, Math.min(8, account.length())));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfService.render(statement));
    }
}
