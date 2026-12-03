package core.instrument;

/**
 * Supported coupon payment and compounding frequencies.
 *
 * <p>Maps standard integer periods-per-year codes ({@code 1, 2, 4, 12}) to discrete
 * annual, semiannual, quarterly, and monthly schedules.</p>
 */
public enum CouponFrequency {

    /** 1 coupon period per year (12 months per period). */
    ANNUAL(1),
    /** 2 coupon periods per year (6 months per period). */
    SEMIANNUAL(2),
    /** 4 coupon periods per year (3 months per period). */
    QUARTERLY(4),
    /** 12 coupon periods per year (1 month per period). */
    MONTHLY(12);

    private final int periodsPerYear;

    CouponFrequency(int periodsPerYear) {
        this.periodsPerYear = periodsPerYear;
    }

    /**
     * Returns the number of coupon periods per year ({@code 1, 2, 4, or 12}).
     *
     * @return integer compounding/coupon frequency per year
     */
    public int periodsPerYear() {
        return periodsPerYear;
    }

    /**
     * Returns the number of calendar months in one regular coupon period ({@code 12 / periodsPerYear}).
     *
     * @return months per regular period
     */
    public int monthsPerPeriod() {
        return 12 / periodsPerYear;
    }

    /**
     * Resolves an integer periods-per-year value to the corresponding {@link CouponFrequency}.
     *
     * @param periodsPerYear frequency integer; must be {@code 1, 2, 4, or 12}
     * @return matching {@link CouponFrequency}
     * @throws InvalidBondException if {@code periodsPerYear} is not supported
     */
    public static CouponFrequency fromPeriodsPerYear(int periodsPerYear) {
        for (CouponFrequency frequency : values()) {
            if (frequency.periodsPerYear == periodsPerYear) {
                return frequency;
            }
        }
        throw new InvalidBondException(
                "Unsupported coupon frequency: " + periodsPerYear + ". Supported values: 1, 2, 4, 12.");
    }
}
