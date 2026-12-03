package core.instrument;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link Bond} models, immutability, and constructor validation.
 */
class BondModelTest {

    private static final LocalDate ISSUE = LocalDate.of(2026, 1, 1);
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 1);
    private static final LocalDate MATURITY = LocalDate.of(2028, 1, 1);

    @Test
    void constructsValidFixedRateZeroCouponAndAmortizingBonds() {
        FixedRateBond fixed = new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.08"),
                CouponFrequency.SEMIANNUAL,
                ISSUE,
                MATURITY,
                SETTLE,
                "30/360US",
                BusinessDayConvention.MODIFIED_FOLLOWING,
                "WEEKEND_ONLY");
        assertEquals(new BigDecimal("1000"), fixed.faceValue());
        assertEquals(2, fixed.frequency().periodsPerYear());

        ZeroCouponBond zero = new ZeroCouponBond(
                new BigDecimal("1000"),
                1,
                ISSUE,
                MATURITY,
                SETTLE,
                "ACT/365F",
                BusinessDayConvention.FOLLOWING,
                "WEEKEND_ONLY");
        assertEquals(BigDecimal.ZERO, zero.couponRate());

        List<PrincipalRepayment> mutable = new ArrayList<>();
        mutable.add(new PrincipalRepayment(LocalDate.of(2027, 1, 1), new BigDecimal("400")));
        mutable.add(new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("600")));

        AmortizingBond amortizing = new AmortizingBond(
                new BigDecimal("1000.00"),
                new BigDecimal("0.06"),
                CouponFrequency.ANNUAL,
                ISSUE,
                MATURITY,
                SETTLE,
                "30E/360",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                mutable);

        // Mutating original list must not affect immutable bond
        mutable.clear();
        assertEquals(2, amortizing.principalRepayments().size());
        assertThrows(UnsupportedOperationException.class, () ->
                amortizing.principalRepayments().add(
                        new PrincipalRepayment(MATURITY, BigDecimal.ONE)));
    }

    @Test
    void rejectsNonPositiveFaceValue() {
        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                BigDecimal.ZERO,
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));

        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("-100"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));
    }

    @Test
    void rejectsNegativeCouponRateOrNonZeroOnZeroCouponBond() {
        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("-0.01"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));

        assertThrows(InvalidBondException.class, () -> new ZeroCouponBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY",
                false, StubConvention.SHORT_FIRST));
    }

    @Test
    void rejectsUnsupportedFrequency() {
        InvalidBondException ex = assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                3,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));
        assertTrue(ex instanceof BondEngineException);
    }

    @Test
    void rejectsMaturityNotAfterSettlementOrSettlementBeforeIssue() {
        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, MATURITY,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));

        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, MATURITY.plusDays(1),
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));

        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, ISSUE.minusDays(1),
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));
    }

    @Test
    void rejectsNullOrBlankRequiredFields() {
        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                null, new BigDecimal("0.05"), CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));

        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "  ", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY"));

        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", null, "WEEKEND_ONLY"));

        assertThrows(InvalidBondException.class, () -> new FixedRateBond(
                new BigDecimal("1000"), new BigDecimal("0.05"), CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, null));
    }

    @Test
    void rejectsInvalidAmortizationSchedules() {
        // Sum does not equal face value
        assertThrows(InvalidBondException.class, () -> new AmortizingBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY",
                List.of(
                        new PrincipalRepayment(LocalDate.of(2027, 1, 1), new BigDecimal("400")),
                        new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("500")))));

        // Negative principal repayment
        assertThrows(InvalidBondException.class, () ->
                new PrincipalRepayment(MATURITY, new BigDecimal("-10")));

        // Out-of-order / duplicate dates
        assertThrows(InvalidBondException.class, () -> new AmortizingBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY",
                List.of(
                        new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("500")),
                        new PrincipalRepayment(LocalDate.of(2027, 1, 1), new BigDecimal("500")))));

        // Empty list
        assertThrows(InvalidBondException.class, () -> new AmortizingBond(
                new BigDecimal("1000"),
                new BigDecimal("0.05"),
                CouponFrequency.ANNUAL,
                ISSUE, MATURITY, SETTLE,
                "30/360US", BusinessDayConvention.UNADJUSTED, "WEEKEND_ONLY",
                List.of()));
    }
}
