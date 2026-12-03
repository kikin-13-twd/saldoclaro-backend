package com.saldoclaro.service;

import java.math.BigDecimal;
import java.util.Locale;

final class Money {
    private Money() {}

    static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    static String format(BigDecimal amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }

    static BigDecimal orZero(BigDecimal value) {
        return value == null ? ZERO : value;
    }
}
