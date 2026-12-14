package com.ledgerpilot.ledgerpilot_backend;

import com.ledgerpilot.ledgerpilot_backend.common.domain.Money;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class MoneyTests {
    @Test void additionUsesExactDecimalAmountsAndRejectsMixedCurrencies() {
        var sum = new Money(new BigDecimal("0.10"), "LKR").add(new Money(new BigDecimal("0.20"), "LKR"));
        assertEquals(new BigDecimal("0.30"), sum.amount());
        assertThrows(IllegalArgumentException.class, () -> sum.add(new Money(BigDecimal.ONE, "USD")));
    }
    @Test void currencyPrecisionAndStorageBoundariesAreEnforced() {
        assertThrows(ArithmeticException.class, () -> new Money(new BigDecimal("1.001"), "LKR"));
        assertThrows(ArithmeticException.class, () -> new Money(new BigDecimal("1.1"), "JPY"));
        assertEquals(new BigDecimal("1.001"), new Money(new BigDecimal("1.001"), "KWD").amount());
        assertThrows(IllegalArgumentException.class, () -> new Money(new BigDecimal("1000000000000000"), "USD"));
        assertThrows(IllegalArgumentException.class, () -> new Money(BigDecimal.ONE, "XXX"));
    }
    @Test void taxRoundsOnceUsingHalfEvenAndRejectsInvalidRates() {
        var amount = new Money(new BigDecimal("0.05"), "LKR");
        assertEquals(new BigDecimal("0.00"), amount.tax(new BigDecimal("10")).amount());
        assertEquals(new BigDecimal("0.02"), new Money(new BigDecimal("0.15"), "LKR").tax(new BigDecimal("10")).amount());
        assertThrows(IllegalArgumentException.class, () -> amount.tax(new BigDecimal("100.0001")));
        assertThrows(IllegalArgumentException.class, () -> amount.tax(new BigDecimal("-1")));
    }
}

