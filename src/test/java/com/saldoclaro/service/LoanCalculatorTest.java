package com.saldoclaro.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class LoanCalculatorTest {

    @Test
    void sumaElInteresAlMonto() {
        assertThat(LoanCalculator.total(new BigDecimal("1000.00"), new BigDecimal("10"))).isEqualByComparingTo("1100.00");
    }

    @Test
    void sinInteresElTotalEsElMonto() {
        assertThat(LoanCalculator.total(new BigDecimal("1200.00"), BigDecimal.ZERO)).isEqualByComparingTo("1200.00");
    }

    @Test
    void redondeaADosDecimales() {
        // 333.33 * 1.125 = 374.99625 -> 375.00
        assertThat(LoanCalculator.total(new BigDecimal("333.33"), new BigDecimal("12.5"))).isEqualByComparingTo("375.00");
    }
}
