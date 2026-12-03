package core.pricing;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Pure-{@link BigDecimal} transcendental and power helpers ({@code base^exponent})
 * with no {@code double} or {@link Math#pow} fallback.
 */
final class BigDecimalMath {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal UPPER_LN_BOUND = new BigDecimal("1.1");
    private static final BigDecimal LOWER_LN_BOUND = new BigDecimal("0.9");
    private static final BigDecimal HALF = new BigDecimal("0.5");

    private BigDecimalMath() {
    }

    /**
     * Computes {@code base^exponent} using pure {@link BigDecimal} arithmetic.
     *
     * <p>Splits {@code exponent = n + r} where {@code n = floor(exponent)} and {@code r in [0, 1)}.
     * Integer powers use exact exponentiation by squaring; fractional exponents use
     * {@code base^n * exp(r * ln(base))} evaluated at guard precision.</p>
     *
     * @param base positive base ({@code > 0})
     * @param exponent real exponent
     * @param mc target {@link MathContext}
     * @return {@code base^exponent} rounded to {@code mc}
     */
    static BigDecimal pow(BigDecimal base, BigDecimal exponent, MathContext mc) {
        if (base.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Base must be strictly positive, got: " + base);
        }
        if (exponent.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ONE;
        }
        if (base.compareTo(BigDecimal.ONE) == 0) {
            return BigDecimal.ONE;
        }

        MathContext internalMc = new MathContext(mc.getPrecision() + 12, RoundingMode.HALF_EVEN);
        BigDecimal integerPart = exponent.setScale(0, RoundingMode.FLOOR);
        BigDecimal fractionalPart = exponent.subtract(integerPart, internalMc);

        long n = integerPart.longValueExact();
        BigDecimal intPow = powInt(base, n, internalMc);

        if (fractionalPart.compareTo(BigDecimal.ZERO) == 0) {
            return intPow.round(mc);
        }

        BigDecimal lnBase = ln(base, internalMc);
        BigDecimal fracPow = exp(fractionalPart.multiply(lnBase, internalMc), internalMc);
        return intPow.multiply(fracPow, internalMc).round(mc);
    }

    private static BigDecimal powInt(BigDecimal base, long exp, MathContext mc) {
        if (exp == 0L) {
            return BigDecimal.ONE;
        }
        boolean negative = exp < 0L;
        long e = negative ? -exp : exp;
        BigDecimal result = BigDecimal.ONE;
        BigDecimal factor = base;
        while (e > 0L) {
            if ((e & 1L) == 1L) {
                result = result.multiply(factor, mc);
            }
            e >>= 1;
            if (e > 0L) {
                factor = factor.multiply(factor, mc);
            }
        }
        return negative ? BigDecimal.ONE.divide(result, mc) : result;
    }

    private static BigDecimal ln(BigDecimal x, MathContext mc) {
        int reductions = 0;
        BigDecimal current = x;
        while (current.compareTo(UPPER_LN_BOUND) > 0 || current.compareTo(LOWER_LN_BOUND) < 0) {
            current = current.sqrt(mc);
            reductions++;
        }

        BigDecimal u = current.subtract(BigDecimal.ONE, mc)
                .divide(current.add(BigDecimal.ONE, mc), mc);
        BigDecimal uSquared = u.multiply(u, mc);
        BigDecimal termPower = u;
        BigDecimal sum = u;
        BigDecimal threshold = BigDecimal.ONE.movePointLeft(mc.getPrecision() + 2);

        for (int k = 3; ; k += 2) {
            termPower = termPower.multiply(uSquared, mc);
            BigDecimal term = termPower.divide(BigDecimal.valueOf(k), mc);
            sum = sum.add(term, mc);
            if (term.abs().compareTo(threshold) < 0) {
                break;
            }
        }

        BigDecimal result = sum.multiply(TWO, mc);
        for (int i = 0; i < reductions; i++) {
            result = result.multiply(TWO, mc);
        }
        return result;
    }

    private static BigDecimal exp(BigDecimal z, MathContext mc) {
        if (z.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ONE;
        }
        int halvings = 0;
        BigDecimal scaled = z;
        while (scaled.abs().compareTo(HALF) > 0) {
            scaled = scaled.divide(TWO, mc);
            halvings++;
        }

        BigDecimal sum = BigDecimal.ONE;
        BigDecimal term = BigDecimal.ONE;
        BigDecimal threshold = BigDecimal.ONE.movePointLeft(mc.getPrecision() + 2);

        for (int k = 1; ; k++) {
            term = term.multiply(scaled, mc).divide(BigDecimal.valueOf(k), mc);
            sum = sum.add(term, mc);
            if (term.abs().compareTo(threshold) < 0) {
                break;
            }
        }

        for (int i = 0; i < halvings; i++) {
            sum = sum.multiply(sum, mc);
        }
        return sum;
    }
}
