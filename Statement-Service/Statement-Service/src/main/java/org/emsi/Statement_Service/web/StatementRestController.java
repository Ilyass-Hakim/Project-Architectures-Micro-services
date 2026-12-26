package org.emsi.Statement_Service.web;

import java.time.YearMonth;
import java.util.List;

import org.emsi.Statement_Service.dto.GenerationResultDTO;
import org.emsi.Statement_Service.dto.StatementDTO;
import org.emsi.Statement_Service.service.StatementJobService;
import org.emsi.Statement_Service.service.StatementQueryService;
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

    public StatementRestController(StatementJobService jobService, StatementQueryService queryService) {
        this.jobService = jobService;
        this.queryService = queryService;
    }

    @PostMapping("/generate")
    public GenerationResultDTO generate(@RequestParam(required = false) YearMonth period) {
        return jobService.generate(period == null ? YearMonth.now().minusMonths(1) : period);
    }

    @GetMapping
    public List<StatementDTO> findAll(@RequestParam(required = false) String period) {
        return queryService.findAll(period);
    }

    @GetMapping("/customer/{customerId}")
    public List<StatementDTO> findByCustomer(@PathVariable Long customerId) {
        return queryService.findByCustomer(customerId);
    }

    @GetMapping("/{id}")
    public StatementDTO findById(@PathVariable Long id) {
        return queryService.findById(id);
    }
}
