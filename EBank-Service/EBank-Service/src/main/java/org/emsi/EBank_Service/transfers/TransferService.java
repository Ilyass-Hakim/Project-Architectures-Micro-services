package org.emsi.EBank_Service.transfers;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.emsi.EBank_Service.entities.AccountOperation;
import org.emsi.EBank_Service.entities.BankAccount;
import org.emsi.EBank_Service.enums.OperationType;
import org.emsi.EBank_Service.events.OperationEvent;
import org.emsi.EBank_Service.exceptions.BankAccountNotFoundException;
import org.emsi.EBank_Service.repository.AccountOperationRepository;
import org.emsi.EBank_Service.repository.BankAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BankAccountRepository accounts;
    private final AccountOperationRepository operations;
    private final TransferRepository transfers;
    private final ApplicationEventPublisher events;
    private final BigDecimal maxAmount;
    private final BigDecimal dailyLimit;

    public TransferService(BankAccountRepository accounts, AccountOperationRepository operations,
                           TransferRepository transfers, ApplicationEventPublisher events,
                           @Value("${ebank.transfers.max-amount:50000}") BigDecimal maxAmount,
                           @Value("${ebank.transfers.daily-limit:100000}") BigDecimal dailyLimit) {
        this.accounts = accounts;
        this.operations = operations;
        this.transfers = transfers;
        this.events = events;
        this.maxAmount = maxAmount;
        this.dailyLimit = dailyLimit;
    }

    public record Outcome(TransferResponseDTO transfer, boolean replayed) {
    }

    @Transactional
    public Outcome transfer(TransferRequestDTO request, String idempotencyKey, Long customerId, String initiatedBy) {
        var previous = transfers.findByInitiatorCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (previous.isPresent()) {
            Transfer existing = previous.get();
            boolean same = existing.getSourceAccountId().equals(request.sourceAccountId())
                    && existing.getDestinationAccountId().equals(request.destinationAccountId())
                    && existing.getAmount().compareTo(request.amount()) == 0;
            if (!same) throw new IdempotencyConflictException();
            return new Outcome(TransferResponseDTO.of(existing, "SENT"), true);
        }

        BigDecimal amount = request.amount();
        if (request.sourceAccountId().equals(request.destinationAccountId()))
            throw new TransferRejectedException("Le compte destinataire doit être différent du compte à débiter.");
        if (amount.compareTo(maxAmount) > 0)
            throw new TransferRejectedException("Le montant dépasse le plafond de %s par virement.".formatted(maxAmount.toPlainString()));

        String first = request.sourceAccountId().compareTo(request.destinationAccountId()) < 0
                ? request.sourceAccountId() : request.destinationAccountId();
        String second = first.equals(request.sourceAccountId()) ? request.destinationAccountId() : request.sourceAccountId();
        BankAccount firstLocked = accounts.findForUpdate(first).orElseThrow(() -> new BankAccountNotFoundException(first));
        BankAccount secondLocked = accounts.findForUpdate(second).orElseThrow(() -> new BankAccountNotFoundException(second));
        BankAccount source = firstLocked.getId().equals(request.sourceAccountId()) ? firstLocked : secondLocked;
        BankAccount destination = source == firstLocked ? secondLocked : firstLocked;

        if (!Objects.equals(source.getCustomerId(), customerId)) throw new TransferForbiddenException();
        if (!source.getCurrency().equals(destination.getCurrency()))
            throw new TransferRejectedException("Les deux comptes doivent être tenus dans la même devise.");
        BigDecimal sentToday = transfers.totalSentSince(customerId, LocalDate.now().atStartOfDay());
        if (sentToday.add(amount).compareTo(dailyLimit) > 0)
            throw new TransferRejectedException("Ce virement dépasse votre plafond journalier de %s.".formatted(dailyLimit.toPlainString()));
        if (BigDecimal.valueOf(source.getBalance()).compareTo(amount) < 0)
            throw new TransferRejectedException("Solde insuffisant sur le compte à débiter.");

        double value = amount.doubleValue();
        String label = request.description() == null || request.description().isBlank() ? null : request.description().strip();
        source.setBalance(round(source.getBalance() - value));
        destination.setBalance(round(destination.getBalance() + value));
        accounts.save(source);
        accounts.save(destination);

        AccountOperation debit = record(source, OperationType.DEBIT, value, text("Virement vers", destination.getId(), label));
        AccountOperation credit = record(destination, OperationType.CREDIT, value, text("Virement de", source.getId(), label));

        Transfer transfer = transfers.save(Transfer.builder()
                .reference(newReference())
                .sourceAccountId(source.getId())
                .destinationAccountId(destination.getId())
                .amount(amount)
                .currency(source.getCurrency())
                .description(label)
                .initiatorCustomerId(customerId)
                .initiatedBy(initiatedBy)
                .idempotencyKey(idempotencyKey)
                .debitOperationId(debit.getId())
                .creditOperationId(credit.getId())
                .createdAt(LocalDateTime.now())
                .build());
        return new Outcome(TransferResponseDTO.of(transfer, "SENT"), false);
    }

    @Transactional(readOnly = true)
    public List<TransferResponseDTO> transfersOf(Long customerId) {
        Set<String> owned = accounts.findByCustomerId(customerId).stream().map(BankAccount::getId).collect(Collectors.toSet());
        if (owned.isEmpty()) return List.of();
        return transfers.findInvolving(owned).stream()
                .map(transfer -> TransferResponseDTO.of(transfer, direction(transfer, owned)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TransferResponseDTO> allTransfers() {
        return transfers.findAllByOrderByCreatedAtDesc().stream().map(transfer -> TransferResponseDTO.of(transfer, "SENT")).toList();
    }

    @Transactional(readOnly = true)
    public TransferLimitsDTO limits(Long customerId) {
        return new TransferLimitsDTO(maxAmount, dailyLimit, transfers.totalSentSince(customerId, LocalDate.now().atStartOfDay()));
    }

    private AccountOperation record(BankAccount account, OperationType type, double amount, String description) {
        AccountOperation operation = operations.save(AccountOperation.builder()
                .accountId(account.getId())
                .type(type)
                .amount(amount)
                .balanceAfter(account.getBalance())
                .description(description)
                .build());
        events.publishEvent(new OperationEvent(operation.getId(), account.getId(), account.getCustomerId(),
                operation.getType(), operation.getAmount(), account.getCurrency(),
                operation.getBalanceAfter(), operation.getOperationDate()));
        return operation;
    }

    private static String direction(Transfer transfer, Set<String> owned) {
        boolean sent = owned.contains(transfer.getSourceAccountId());
        boolean received = owned.contains(transfer.getDestinationAccountId());
        if (sent && received) return "INTERNAL";
        return sent ? "SENT" : "RECEIVED";
    }

    private static String text(String prefix, String accountId, String label) {
        String compact = accountId.replace("-", "").toUpperCase();
        String shortId = compact.substring(0, Math.min(4, compact.length())) + " " + compact.substring(Math.min(4, compact.length()), Math.min(8, compact.length()));
        String text = prefix + " " + shortId.strip();
        return label == null ? text : text + " - " + label;
    }

    private static double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    private static String newReference() {
        StringBuilder suffix = new StringBuilder();
        for (int i = 0; i < 6; i++) suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return "VIR-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + suffix;
    }
}
