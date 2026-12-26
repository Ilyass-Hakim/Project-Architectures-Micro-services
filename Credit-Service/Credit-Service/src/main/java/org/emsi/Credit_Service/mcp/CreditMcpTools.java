package org.emsi.Credit_Service.mcp;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import org.emsi.Credit_Service.dto.CreditRequestDTO;
import org.emsi.Credit_Service.dto.CreditResponseDTO;
import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.service.CreditRequestService;
import org.emsi.Credit_Service.service.TelegramLinkService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import jakarta.validation.Validator;

@Component
public class CreditMcpTools {

    private final TelegramLinkService linkService;
    private final CreditRequestService creditRequestService;
    private final Validator validator;

    public CreditMcpTools(TelegramLinkService linkService, CreditRequestService creditRequestService,
                          Validator validator) {
        this.linkService = linkService;
        this.creditRequestService = creditRequestService;
        this.validator = validator;
    }

    @McpTool(name = "linkTelegramAccount",
            description = "Link a Telegram chat to the E-Bank customer who generated the one-time link code",
            annotations = @McpAnnotations(readOnlyHint = false, destructiveHint = false))
    public String linkTelegramAccount(
            @McpToolParam(description = "Telegram chat id") String chatId,
            @McpToolParam(description = "One-time link code generated from the E-Bank web space") String code) {
        linkService.link(chatId, code);
        return "LINKED";
    }

    @McpTool(name = "isTelegramAccountLinked",
            description = "Tell whether a Telegram chat is linked to an E-Bank customer",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public boolean isTelegramAccountLinked(@McpToolParam(description = "Telegram chat id") String chatId) {
        try {
            linkService.customerIdForChat(chatId);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @McpTool(name = "getLinkedCustomerId",
            description = "Get the id of the E-Bank customer linked to a Telegram chat",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public Long getLinkedCustomerId(@McpToolParam(description = "Telegram chat id") String chatId) {
        return linkService.customerIdForChat(chatId);
    }

    @McpTool(name = "submitCreditRequest",
            description = "Submit a credit request for the customer linked to a Telegram chat, after explicit confirmation",
            annotations = @McpAnnotations(readOnlyHint = false, destructiveHint = false))
    public CreditResponseDTO submitCreditRequest(
            @McpToolParam(description = "Telegram chat id") String chatId,
            @McpToolParam(description = "Amount in MAD, between 1000 and 5000000") BigDecimal amount,
            @McpToolParam(description = "Duration in months, between 6 and 360") Integer durationMonths) {
        Long customerId = linkService.customerIdForChat(chatId);
        CreditRequestDTO request = CreditRequestDTO.builder().amount(amount).durationMonths(durationMonths).build();
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException(violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", ")));
        }
        return creditRequestService.submit(customerId, request, Channel.TELEGRAM);
    }

    @McpTool(name = "getMyCreditRequests",
            description = "List the credit requests of the customer linked to a Telegram chat, newest first",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public List<CreditResponseDTO> getMyCreditRequests(@McpToolParam(description = "Telegram chat id") String chatId) {
        return creditRequestService.findByCustomer(linkService.customerIdForChat(chatId));
    }

    @McpTool(name = "getCreditRequestStatus",
            description = "Get one credit request of the customer linked to a Telegram chat by its reference",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false))
    public CreditResponseDTO getCreditRequestStatus(
            @McpToolParam(description = "Telegram chat id") String chatId,
            @McpToolParam(description = "Credit request reference, for example CR-20261221-ABC123") String reference) {
        return creditRequestService.findByReferenceForCustomer(reference.trim().toUpperCase(),
                linkService.customerIdForChat(chatId));
    }
}
