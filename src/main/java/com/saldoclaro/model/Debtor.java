package com.saldoclaro.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "debtors")
@Getter @Setter @NoArgsConstructor
public class Debtor {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private UUID collectorId;
    /** Cuenta del deudor (el deudor se da de alta solo, con el código del cobrador). */
    private UUID userId;
    private String name;
    @Enumerated(EnumType.STRING)
    private DebtorType type;
    private String tradeName = "";
    private String phone = "";
    private String address = "";
    private String notes = "";
    private Instant createdAt = Instant.now();

    public boolean isAccountActive() {
        return userId != null;
    }
}
