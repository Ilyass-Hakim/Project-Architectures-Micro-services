package org.emsi.Statement_Service.entities;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"accountId", "period"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankStatement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String accountId;

    private Long customerId;

    @Column(nullable = false, length = 7)
    private String period;

    private String currency;

    private double openingBalance;

    private double closingBalance;

    private double totalCredit;

    private double totalDebit;

    private int operationsCount;

    @Column(nullable = false)
    private LocalDateTime generatedAt;

    @Builder.Default
    @OneToMany(mappedBy = "statement", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("operationDate ASC")
    private List<StatementLine> lines = new ArrayList<>();

    public void addLine(StatementLine line) {
        line.setStatement(this);
        lines.add(line);
    }

    public void replaceWith(BankStatement fresh) {
        customerId = fresh.customerId;
        currency = fresh.currency;
        openingBalance = fresh.openingBalance;
        closingBalance = fresh.closingBalance;
        totalCredit = fresh.totalCredit;
        totalDebit = fresh.totalDebit;
        operationsCount = fresh.operationsCount;
        generatedAt = fresh.generatedAt;
        lines.clear();
        List.copyOf(fresh.lines).forEach(this::addLine);
    }
}
