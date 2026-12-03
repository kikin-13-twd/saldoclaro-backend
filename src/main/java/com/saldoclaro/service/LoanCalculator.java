package com.saldoclaro.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Reglas de cálculo de un préstamo (las mismas que RegisterDebtUseCase de la app). */
public final class LoanCalculator {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private LoanCalculator() {}

    /** Total a pagar = monto + interés, redondeado a 2 decimales. */
    public static BigDecimal total(BigDecimal principal, BigDecimal interestPercent) {
        return principal.multiply(HUNDRED.add(interestPercent)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }
}
