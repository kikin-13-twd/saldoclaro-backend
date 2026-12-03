package com.saldoclaro.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
@Getter @Setter @NoArgsConstructor
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID debtorId;
    /** Préstamo al que se aplica; null = se reparte entre las deudas abiertas. */
    private UUID debtId;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private PaymentMethod method;
    private Instant paidAt;
    @Enumerated(EnumType.STRING)
    private PaymentStatus status;
    private String note = "";
    private Instant createdAt = Instant.now();
}
