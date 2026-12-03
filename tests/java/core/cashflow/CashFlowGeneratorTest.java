package core.cashflow;

import core.instrument.AmortizingBond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.InvalidBondException;
import core.instrument.PrincipalRepayment;
import core.instrument.ZeroCouponBond;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link CashFlowGenerator} and {@link CashFlow}.
 */
class CashFlowGeneratorTest {

    @Test
    void generatesFixedRateAnnualCashFlows() {
        FixedRateBond bond = new FixedRateBond(
                new BigDecimal("1000"),
                new BigDecimal("0.10"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");

        List<CashFlow> flows = CashFlowGenerator.generate(bond);
        assertEquals(2, flows.size());

        assertEquals(LocalDate.of(2027, 1, 1), flows.get(0).paymentDate());
        assertAmount(new BigDecimal("100"), flows.get(0).couponAmount());
        assertAmount(BigDecimal.ZERO, flows.get(0).principalAmount());
        assertAmount(new BigDecimal("100"), flows.get(0).totalAmount());

        assertEquals(LocalDate.of(2028, 1, 1), flows.get(1).paymentDate());
        assertAmount(new BigDecimal("100"), flows.get(1).couponAmount());
        assertAmount(new BigDecimal("1000"), flows.get(1).principalAmount());
        assertAmount(new BigDecimal("1100"), flows.get(1).totalAmount());

        assertThrows(UnsupportedOperationException.class, () -> flows.remove(0));
    }

    @Test
    void generatesZeroCouponSingleRedemption() {
        ZeroCouponBond zero = new ZeroCouponBond(
                new BigDecimal("1000"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2029, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY");

        List<CashFlow> flows = CashFlowGenerator.generate(zero);
        assertEquals(1, flows.size());
        assertEquals(LocalDate.of(2029, 1, 1), flows.get(0).paymentDate());
        assertAmount(BigDecimal.ZERO, flows.get(0).couponAmount());
        assertAmount(new BigDecimal("1000"), flows.get(0).principalAmount());
        assertAmount(new BigDecimal("1000"), flows.get(0).totalAmount());
    }

    @Test
    void generatesAmortizingBondCashFlowsWithDecliningPrincipal() {
        // Face = 1000, coupon = 10% annual, 2 years, repay 400 at Y1 and 600 at Y2
        // Y1 coupon = 1000 * 0.10 * 1 = 100; total = 500
        // Y2 coupon = 600 * 0.10 * 1 = 60; total = 660
        AmortizingBond bond = new AmortizingBond(
                new BigDecimal("1000"),
                new BigDecimal("0.10"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                List.of(
                        new PrincipalRepayment(LocalDate.of(2027, 1, 1), new BigDecimal("400")),
                        new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("600"))));

        List<CashFlow> flows = CashFlowGenerator.generate(bond);
        assertEquals(2, flows.size());

        assertAmount(new BigDecimal("100"), flows.get(0).couponAmount());
        assertAmount(new BigDecimal("400"), flows.get(0).principalAmount());
        assertAmount(new BigDecimal("500"), flows.get(0).totalAmount());

        assertAmount(new BigDecimal("60"), flows.get(1).couponAmount());
        assertAmount(new BigDecimal("600"), flows.get(1).principalAmount());
        assertAmount(new BigDecimal("660"), flows.get(1).totalAmount());
    }

    @Test
    void rejectsAmortizingRepaymentOffCouponSchedule() {
        AmortizingBond misaligned = new AmortizingBond(
                new BigDecimal("1000"),
                new BigDecimal("0.10"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2026, 1, 1),
                "30/360US",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                List.of(
                        new PrincipalRepayment(LocalDate.of(2027, 6, 1), new BigDecimal("400")),
                        new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("600"))));

        assertThrows(InvalidBondException.class, () -> CashFlowGenerator.generate(misaligned));
    }

    private static void assertAmount(BigDecimal expected, BigDecimal actual) {
        assertEquals(0, expected.compareTo(actual),
                "Expected " + expected + " but got " + actual);
    }
}
