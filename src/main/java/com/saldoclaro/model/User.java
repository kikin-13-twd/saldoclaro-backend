package com.saldoclaro.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private String name;
    private String phone;
    @Enumerated(EnumType.STRING)
    private Role role;
    private String pinHash;
    private boolean verified;

    /** Solo cobradores: el código que le da a sus deudores para que se liguen con él. */
    private String collectorCode;

    // Datos del deudor capturados al registrarse; se usan al verificar el OTP
    private String pendingCollectorCode;
    @Enumerated(EnumType.STRING)
    private DebtorType pendingDebtorType;
    private String pendingTradeName;
    private String pendingAddress;
    private String pendingNotes;

    private String otpHash;
    private Instant otpExpiresAt;
    private int otpAttempts;
    private int failedLogins;
    private Instant lockedUntil;
    private Instant createdAt = Instant.now();
}
