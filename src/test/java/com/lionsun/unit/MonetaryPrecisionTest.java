package com.lionsun.unit;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Arithmetic acceptance examples only; does not change production financial rules. */
class MonetaryPrecisionTest {

    @Test
    void decimalAmountsAddExactlyToOneSol() {
        BigDecimal total = new BigDecimal("0.10").add(new BigDecimal("0.20"))
                .add(new BigDecimal("0.70"));

        assertEquals(new BigDecimal("1.00"), total);
    }

    @Test
    void partialAmountsReconcileWithoutFloatingPointResidue() {
        BigDecimal remaining = new BigDecimal("100.00")
                .subtract(new BigDecimal("33.33"))
                .subtract(new BigDecimal("33.33"))
                .subtract(new BigDecimal("33.34"));

        assertEquals(new BigDecimal("0.00"), remaining);
    }

    @Test
    void fractionalCentCannotBeSilentlyConvertedToTwoDecimals() {
        assertThrows(ArithmeticException.class,
                () -> new BigDecimal("12.345").setScale(2, RoundingMode.UNNECESSARY));
        assertEquals(new BigDecimal("12.30"),
                new BigDecimal("12.300").setScale(2, RoundingMode.UNNECESSARY));
    }
}
