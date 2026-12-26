package org.emsi.Credit_Service.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.emsi.Credit_Service.clients.CustomerRestClient;
import org.emsi.Credit_Service.dto.CreditRequestDTO;
import org.emsi.Credit_Service.dto.CreditResponseDTO;
import org.emsi.Credit_Service.dto.CreditStatsDTO;
import org.emsi.Credit_Service.dto.DecisionDTO;
import org.emsi.Credit_Service.entities.CreditRequest;
import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.enums.CreditStatus;
import org.emsi.Credit_Service.events.CreditEvent;
import org.emsi.Credit_Service.exceptions.CreditAccessDeniedException;
import org.emsi.Credit_Service.exceptions.CreditAlreadyDecidedException;
import org.emsi.Credit_Service.exceptions.CreditRequestNotFoundException;
import org.emsi.Credit_Service.exceptions.CustomerNotFoundException;
import org.emsi.Credit_Service.exceptions.CustomerServiceUnavailableException;
import org.emsi.Credit_Service.exceptions.InvalidDecisionException;
import org.emsi.Credit_Service.mappers.CreditRequestMapper;
import org.emsi.Credit_Service.repository.CreditRequestRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import feign.FeignException;

@Service
@Transactional
public class CreditRequestServiceImpl implements CreditRequestService {

    private static final String REFERENCE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final DateTimeFormatter REFERENCE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final CreditRequestRepository repository;
    private final CreditRequestMapper mapper;
    private final CustomerRestClient customerRestClient;
    private final ApplicationEventPublisher events;
    private final SecureRandom random = new SecureRandom();

    public CreditRequestServiceImpl(CreditRequestRepository repository, CreditRequestMapper mapper,
                                    CustomerRestClient customerRestClient, ApplicationEventPublisher events) {
        this.repository = repository;
        this.mapper = mapper;
        this.customerRestClient = customerRestClient;
        this.events = events;
    }

    @Override
    public CreditResponseDTO submit(Long customerId, CreditRequestDTO request, Channel channel) {
        requireCustomer(customerId);
        CreditRequest credit = CreditRequest.builder()
                .reference(newReference())
                .customerId(customerId)
                .amount(request.getAmount())
                .durationMonths(request.getDurationMonths())
                .channel(channel)
                .status(CreditStatus.PENDING)
                .build();
        return saveAndPublish(credit);
    }

    @Override
    @Transactional(readOnly = true)
    public CreditResponseDTO findByReference(String reference) {
        return mapper.toResponse(getCredit(reference));
    }

    @Override
    @Transactional(readOnly = true)
    public CreditResponseDTO findByReferenceForCustomer(String reference, Long customerId) {
        CreditRequest credit = getCredit(reference);
        if (!credit.getCustomerId().equals(customerId)) throw new CreditAccessDeniedException(reference);
        return mapper.toResponse(credit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditResponseDTO> findByCustomer(Long customerId) {
        return repository.findByCustomerIdOrderBySubmittedAtDesc(customerId).stream()
                .map(mapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditResponseDTO> search(CreditStatus status, LocalDate from, LocalDate to) {
        return inPeriod(from, to)
                .filter(credit -> status == null || credit.getStatus() == status)
                .map(mapper::toResponse).toList();
    }

    @Override
    public CreditResponseDTO decide(String reference, DecisionDTO decision) {
        CreditRequest credit = getCredit(reference);
        if (credit.getStatus() != CreditStatus.PENDING) throw new CreditAlreadyDecidedException(reference);
        if (decision.getDecision() == CreditStatus.PENDING)
            throw new InvalidDecisionException("Decision must be ACCEPTED or REJECTED");
        String reason = decision.getReason() == null ? null : decision.getReason().trim();
        if (decision.getDecision() == CreditStatus.REJECTED && (reason == null || reason.isEmpty()))
            throw new InvalidDecisionException("A reason is required to reject a credit request");
        credit.setStatus(decision.getDecision());
        credit.setDecisionReason(reason == null || reason.isEmpty() ? null : reason);
        credit.setDecidedAt(LocalDateTime.now());
        return saveAndPublish(credit);
    }

    @Override
    @Transactional(readOnly = true)
    public CreditStatsDTO stats(LocalDate from, LocalDate to) {
        List<CreditRequest> credits = inPeriod(from, to).toList();
        double averageDelay = credits.stream()
                .filter(credit -> credit.getDecidedAt() != null)
                .mapToLong(credit -> Duration.between(credit.getSubmittedAt(), credit.getDecidedAt()).toSeconds())
                .average().orElse(-1);
        return CreditStatsDTO.builder()
                .from(from)
                .to(to)
                .total(credits.size())
                .pending(count(credits, CreditStatus.PENDING))
                .accepted(count(credits, CreditStatus.ACCEPTED))
                .rejected(count(credits, CreditStatus.REJECTED))
                .averageDecisionDelaySeconds(averageDelay < 0 ? null : Math.round(averageDelay))
                .build();
    }

    private Stream<CreditRequest> inPeriod(LocalDate from, LocalDate to) {
        Predicate<CreditRequest> afterFrom = credit -> from == null
                || !credit.getSubmittedAt().isBefore(from.atStartOfDay());
        Predicate<CreditRequest> beforeTo = credit -> to == null
                || credit.getSubmittedAt().isBefore(to.plusDays(1).atStartOfDay());
        return repository.findAllByOrderBySubmittedAtDesc().stream().filter(afterFrom.and(beforeTo));
    }

    private static long count(List<CreditRequest> credits, CreditStatus status) {
        return credits.stream().filter(credit -> credit.getStatus() == status).count();
    }

    private CreditResponseDTO saveAndPublish(CreditRequest credit) {
        CreditRequest saved = repository.save(credit);
        events.publishEvent(CreditEvent.from(saved));
        return mapper.toResponse(saved);
    }

    private CreditRequest getCredit(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new CreditRequestNotFoundException(reference));
    }

    private void requireCustomer(Long customerId) {
        try {
            customerRestClient.findCustomerById(customerId);
        } catch (FeignException.NotFound e) {
            throw new CustomerNotFoundException(customerId);
        } catch (FeignException e) {
            throw new CustomerServiceUnavailableException();
        }
    }

    private String newReference() {
        String reference;
        do {
            StringBuilder suffix = new StringBuilder(6);
            for (int i = 0; i < 6; i++) suffix.append(REFERENCE_CHARS.charAt(random.nextInt(REFERENCE_CHARS.length())));
            reference = "CR-" + LocalDate.now().format(REFERENCE_DATE) + "-" + suffix;
        } while (repository.existsByReference(reference));
        return reference;
    }
}
