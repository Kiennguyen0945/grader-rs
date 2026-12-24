package com.example.demo.assignment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FloatToleranceHelperTest {

    @Test
    void acceptedRange_normalValueWithAbsEps_returnsExpectedInterval() {
        FloatToleranceHelper.AcceptedRange range =
                FloatToleranceHelper.acceptedRange(3.14, 0.01, 0.0);

        assertEquals(3.14, range.expected(), 1e-12);
        assertEquals(0.01, range.effectiveTolerance(), 1e-12);
        assertEquals(3.13, range.min(), 1e-12);
        assertEquals(3.15, range.max(), 1e-12);
    }

    @Test
    void acceptedRange_nearZero_usesAbsEps() {
        FloatToleranceHelper.AcceptedRange range =
                FloatToleranceHelper.acceptedRange(0.0, 1e-3, 0.1);

        assertEquals(1e-3, range.effectiveTolerance(), 1e-12);
        assertEquals(-1e-3, range.min(), 1e-12);
        assertEquals(1e-3, range.max(), 1e-12);
    }

    @Test
    void acceptedRange_largeValue_usesRelEpsWhenLargerThanAbsEps() {
        FloatToleranceHelper.AcceptedRange range =
                FloatToleranceHelper.acceptedRange(10_000.0, 1e-4, 1e-3);

        assertEquals(10.0, range.effectiveTolerance(), 1e-12);
        assertEquals(9_990.0, range.min(), 1e-12);
        assertEquals(10_010.0, range.max(), 1e-12);
    }

    @Test
    void acceptedRange_nullTolerances_defaultsToOneEMinusFour() {
        FloatToleranceHelper.AcceptedRange range =
                FloatToleranceHelper.acceptedRange(0.5, null, null);

        assertEquals(FloatToleranceHelper.DEFAULT_EPS, range.effectiveTolerance(), 1e-12);
        assertEquals(0.5 - 1e-4, range.min(), 1e-12);
        assertEquals(0.5 + 1e-4, range.max(), 1e-12);
    }

    @Test
    void isAccepted_handlesBoundsAndNonFiniteValues() {
        assertTrue(FloatToleranceHelper.isAccepted(3.135, 3.14, 0.01, 0.0));
        assertTrue(FloatToleranceHelper.isAccepted(3.145, 3.14, 0.01, 0.0));
        assertTrue(FloatToleranceHelper.isAccepted(1.25, 1.0, 0.25, 0.0));
        assertFalse(FloatToleranceHelper.isAccepted(3.16, 3.14, 0.01, 0.0));
        assertFalse(FloatToleranceHelper.isAccepted(Double.NaN, 3.14, 0.01, 0.0));
        assertFalse(FloatToleranceHelper.isAccepted(Double.POSITIVE_INFINITY, 3.14, 0.01, 0.0));
        assertFalse(FloatToleranceHelper.isAccepted(3.14, Double.NaN, 0.01, 0.0));
    }

    @Test
    void resolveEps_rejectsNegativeAndNonFiniteValues() {
        assertThrows(IllegalArgumentException.class, () -> FloatToleranceHelper.resolveEps(-0.001));
        assertThrows(IllegalArgumentException.class, () -> FloatToleranceHelper.resolveEps(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> FloatToleranceHelper.resolveEps(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,
                () -> FloatToleranceHelper.acceptedRange(Double.NaN, 1e-4, 1e-4));
    }
}
