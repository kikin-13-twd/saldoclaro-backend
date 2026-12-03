package com.saldoclaro.service;

import com.saldoclaro.exception.BadRequestException;
import com.saldoclaro.model.Debt;
import com.saldoclaro.model.DebtStatus;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Reparte un abono entre deudas abiertas: primero la que vence antes. Un abono nunca puede ser mayor al saldo.
 * Modifica las deudas recibidas (saldo y estado); quien lo llama las guarda.
 */
public final class PaymentAllocator {
    private PaymentAllocator() {}

    public static BigDecimal totalPending(List<Debt> debts) {
        return debts.stream().map(Debt::getRemainingAmount).reduce(Money.ZERO, BigDecimal::add);
    }

    public static void apply(List<Debt> openDebts, BigDecimal amount) {
        BigDecimal pending = totalPending(openDebts);
        if (amount.compareTo(pending) > 0) {
            throw new BadRequestException("El abono no puede ser mayor al saldo (" + Money.format(pending) + ")");
        }
        BigDecimal left = amount;
        List<Debt> ordered = openDebts.stream()
                .sorted(Comparator.comparing(Debt::getDueDate).thenComparing(Debt::getCreatedAt))
                .toList();
        for (Debt debt : ordered) {
            if (left.signum() <= 0) break;
            BigDecimal applied = left.min(debt.getRemainingAmount());
            debt.setRemainingAmount(debt.getRemainingAmount().subtract(applied));
            left = left.subtract(applied);
            if (debt.getRemainingAmount().signum() == 0) {
                debt.setStatus(DebtStatus.PAID);
            }
        }
    }
}
