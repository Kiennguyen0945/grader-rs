package com.example.demo.assignment;

/**
 * Pure helper utilities for computing accepted float ranges matching the runner's
 * {@code TOKEN_FLOAT} comparison rule:
 * {@code |actual - expected| <= absEps || |actual - expected| <= relEps * |expected|}.
 */
public final class FloatToleranceHelper {

    public static final double DEFAULT_EPS = 1e-4;

    private FloatToleranceHelper() {
    }

    public record AcceptedRange(
            double expected,
            double min,
            double max,
            double effectiveTolerance
    ) {}

    public static double resolveEps(Double eps) {
        if (eps == null) {
            return DEFAULT_EPS;
        }
        if (!Double.isFinite(eps) || eps < 0.0) {
            throw new IllegalArgumentException("Tolerance must be a finite non-negative number");
        }
        return eps;
    }

    public static double effectiveTolerance(double expected, Double absEps, Double relEps) {
        if (!Double.isFinite(expected)) {
            throw new IllegalArgumentException("Expected value must be finite");
        }
        double resolvedAbs = resolveEps(absEps);
        double resolvedRel = resolveEps(relEps);
        return Math.max(resolvedAbs, resolvedRel * Math.abs(expected));
    }

    public static AcceptedRange acceptedRange(double expected, Double absEps, Double relEps) {
        double tolerance = effectiveTolerance(expected, absEps, relEps);
        return new AcceptedRange(expected, expected - tolerance, expected + tolerance, tolerance);
    }

    public static boolean isAccepted(double actual, double expected, Double absEps, Double relEps) {
        if (!Double.isFinite(actual) || !Double.isFinite(expected)) {
            return false;
        }
        double tolerance = effectiveTolerance(expected, absEps, relEps);
        return Math.abs(actual - expected) <= tolerance;
    }
}
