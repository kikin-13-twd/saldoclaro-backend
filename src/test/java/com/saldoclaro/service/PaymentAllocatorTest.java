package com.saldoclaro.service;

import com.saldoclaro.exception.BadRequestException;
import com.saldoclaro.model.Debt;
import com.saldoclaro.model.DebtStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentAllocatorTest {

    private static Debt debt(String remaining, int dueInDays) {
        Debt d = new Debt();
        d.setOriginalAmount(new BigDecimal(remaining));
        d.setRemainingAmount(new BigDecimal(remaining));
        d.setDueDate(Instant.now().plus(dueInDays, ChronoUnit.DAYS));
        return d;
    }

    @Test
    void aplicaPrimeroLaDeudaQueVenceAntes() {
        Debt later = debt("1000.00", 30);
        Debt sooner = debt("500.00", 5);

        PaymentAllocator.apply(List.of(later, sooner), new BigDecimal("700.00"));

        assertThat(sooner.getRemainingAmount()).isEqualByComparingTo("0");
        assertThat(sooner.getStatus()).isEqualTo(DebtStatus.PAID);
        assertThat(later.getRemainingAmount()).isEqualByComparingTo("800.00");
        assertThat(later.getStatus()).isEqualTo(DebtStatus.ACTIVE);
    }

    @Test
    void unAbonoNoPuedeSerMayorAlSaldo() {
        Debt d = debt("300.00", 10);

        assertThatThrownBy(() -> PaymentAllocator.apply(List.of(d), new BigDecimal("300.01")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("$300.00");
        assertThat(d.getRemainingAmount()).isEqualByComparingTo("300.00");
    }

    @Test
    void pagarTodoElSaldoMarcaLaDeudaComoPagada() {
        Debt d = debt("250.50", 10);

        PaymentAllocator.apply(List.of(d), new BigDecimal("250.50"));

        assertThat(d.getStatus()).isEqualTo(DebtStatus.PAID);
        assertThat(d.getRemainingAmount()).isEqualByComparingTo("0");
    }
}
