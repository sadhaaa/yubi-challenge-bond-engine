package core.calculation;

import core.instrument.AmortizingBond;
import core.instrument.Bond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.PrincipalRepayment;
import core.instrument.ZeroCouponBond;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests the BigDecimal reference path against the double calculation path. */
class CalculationPathParityTest {

    @Test
    @DisplayName("Calculation paths agree for bond types and multiple yields")
    void calculationPathsAgreeAcrossBondTypesAndYields() {
        BondCalculationPath referencePath = new BigDecimalCalculationPath();
        BondCalculationPath doublePath = new DoubleCalculationPath();
        List<Bond> bonds = List.of(
                new FixedRateBond(
                        new BigDecimal("1000"),
                        new BigDecimal("0.05"),
                        CouponFrequency.SEMIANNUAL,
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2029, 1, 1),
                        LocalDate.of(2026, 4, 1),
                        "ACT/ACT-ISDA",
                        BusinessDayConvention.UNADJUSTED,
                        "WEEKEND_ONLY"),
                new ZeroCouponBond(
                        new BigDecimal("1000"),
                        CouponFrequency.QUARTERLY,
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2028, 1, 1),
                        LocalDate.of(2026, 1, 1),
                        "ACT/365F",
                        BusinessDayConvention.UNADJUSTED,
                        "WEEKEND_ONLY"),
                new AmortizingBond(
                        new BigDecimal("1000"),
                        new BigDecimal("0.04"),
                        CouponFrequency.ANNUAL,
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2028, 1, 1),
                        LocalDate.of(2026, 1, 1),
                        "30E/360",
                        BusinessDayConvention.UNADJUSTED,
                        "WEEKEND_ONLY",
                        List.of(
                                new PrincipalRepayment(LocalDate.of(2027, 1, 1), new BigDecimal("400")),
                                new PrincipalRepayment(LocalDate.of(2028, 1, 1), new BigDecimal("600")))));
        double[] yields = {0.02, 0.06, 0.15};

        for (Bond bond : bonds) {
            for (double yield : yields) {
                assertEquals(referencePath.dirtyPrice(bond, yield), doublePath.dirtyPrice(bond, yield),
                        CalculationPathAgreement.ABSOLUTE_TOLERANCE);
                assertEquals(referencePath.accruedInterest(bond), doublePath.accruedInterest(bond),
                        CalculationPathAgreement.ABSOLUTE_TOLERANCE);
                assertEquals(referencePath.macaulayDuration(bond, yield), doublePath.macaulayDuration(bond, yield),
                        CalculationPathAgreement.ABSOLUTE_TOLERANCE);
                assertEquals(referencePath.modifiedDuration(bond, yield), doublePath.modifiedDuration(bond, yield),
                        CalculationPathAgreement.ABSOLUTE_TOLERANCE);
                assertEquals(referencePath.convexity(bond, yield), doublePath.convexity(bond, yield),
                        CalculationPathAgreement.ABSOLUTE_TOLERANCE);
                assertEquals(referencePath.dv01(bond, yield), doublePath.dv01(bond, yield),
                        CalculationPathAgreement.ABSOLUTE_TOLERANCE);
            }
        }
    }
}
