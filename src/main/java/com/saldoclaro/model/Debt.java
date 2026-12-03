package com.saldoclaro.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "debts")
@Getter @Setter @NoArgsConstructor
public class Debt {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID debtorId;
    private String concept;
    private BigDecimal originalAmount;
    private BigDecimal remainingAmount;
    private Instant dueDate;
    @Enumerated(EnumType.STRING)
    private DebtStatus status = DebtStatus.ACTIVE;
    @Enumerated(EnumType.STRING)
    private PaymentFrequency frequency = PaymentFrequency.ONCE;
    private BigDecimal interestPercent = BigDecimal.ZERO;
    private String notes = "";
    @Enumerated(EnumType.STRING)
    private AcceptanceStatus acceptance = AcceptanceStatus.PENDING;
    private Instant acceptedAt;
    private Instant createdAt = Instant.now();

    /** Una deuda "abierta" es la que todavía se puede cobrar: no está pagada ni fue rechazada. */
    public boolean isOpen() {
        return status == DebtStatus.ACTIVE && acceptance != AcceptanceStatus.REJECTED;
    }

    public boolean isOverdue(Instant now) {
        return isOpen() && dueDate.isBefore(now);
    }
}
