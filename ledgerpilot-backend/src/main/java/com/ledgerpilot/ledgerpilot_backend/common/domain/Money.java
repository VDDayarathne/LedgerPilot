package com.ledgerpilot.ledgerpilot_backend.common.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/** Currency-aware exact amounts. Input never rounds silently; calculations round once, HALF_EVEN. */
public record Money(BigDecimal amount, String currency) {
    public Money {
        Objects.requireNonNull(amount, "Amount is required");
        Currency unit = Currency.getInstance(Objects.requireNonNull(currency, "Currency is required"));
        int scale = unit.getDefaultFractionDigits();
        if (scale < 0 || scale > 4) throw new IllegalArgumentException("Unsupported currency precision");
        amount = amount.setScale(scale, RoundingMode.UNNECESSARY);
        if (amount.precision() - amount.scale() > 15) throw new IllegalArgumentException("Amount exceeds storage limit");
    }

    public Money add(Money other) {
        if (!currency.equals(other.currency)) throw new IllegalArgumentException("Currency mismatch");
        return new Money(amount.add(other.amount), currency);
    }

    public Money tax(BigDecimal percent) {
        if (percent.signum() < 0 || percent.compareTo(new BigDecimal("100")) > 0 || percent.stripTrailingZeros().scale() > 4)
            throw new IllegalArgumentException("Tax rate must be between 0 and 100 with at most four decimals");
        return new Money(amount.multiply(percent).movePointLeft(2).setScale(amount.scale(), RoundingMode.HALF_EVEN), currency);
    }
}

