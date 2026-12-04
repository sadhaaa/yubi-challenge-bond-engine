package core.pricing;

import core.instrument.Bond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.StubConvention;
import core.instrument.ZeroCouponBond;
import core.risk.BondRiskMeasures;
import core.risk.BondRiskResult;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares all 90 QuantLib 1.44 vectors using face value 100, UNADJUSTED dates,
 * WEEKEND_ONLY, and periodic compounding at coupon frequency.
 * Absolute tolerances are 1e-6 for clean price, dirty price, accrued interest,
 * Macaulay duration, and modified duration; 1e-5 for convexity and 1e-7 for
 * BPV-adjusted DV01. Engine DV01 is positive and QuantLib BPV is negative for
 * a positive yield bump. The CSV BPV has 8 decimal places, so its rounding
 * error is at most 5e-9. Its second-order correction is about 1e-5, making
 * 1e-8 a meaningful tolerance for checking the correction identity.
 */
class GoldenVectorTest {
    private static final BigDecimal FACE_VALUE = new BigDecimal("100");
    private static final double PRICE_AND_DURATION_TOLERANCE = 1e-6;
    private static final double CONVEXITY_TOLERANCE = 1e-5;
    private static final double DV01_TOLERANCE = 1e-7;
    private static final double BPV_IDENTITY_TOLERANCE = 1e-8;
    private static final String RESOURCE_NAME = "/golden_vectors.csv";

    /** Compares every populated metric on every row and collects all mismatches. */
    @Test
    @DisplayName("Engine matches every QuantLib golden vector within stated tolerances")
    void matchesEveryGoldenVectorAndCollectsAllMismatches() throws IOException {
        List<String> mismatches = new ArrayList<>();
        List<String> rows = readVectorRows();
        int processedRows = 0;

        for (String row : rows) {
            String[] columns = row.split(",", -1);
            processedRows++;

            if (columns.length != 11) {
                mismatches.add("row=" + processedRows + " malformed CSV column count=" + columns.length);
                continue;
            }

            String id = columns[0];
            String dayCount = columns[1];
            BigDecimal yield = new BigDecimal(columns[3]);

            try {
                Scenario scenario = scenarioFor(id);
                LocalDate rowSettlement = LocalDate.parse(columns[2]);

                if (!scenario.settlementDate().equals(rowSettlement)) {
                    mismatches.add(formatMismatch(id, dayCount, yield, "settlement",
                            scenario.settlementDate().toString(), rowSettlement.toString(), "n/a"));
                    continue;
                }

                Bond bond = createBond(scenario, rowSettlement, dayCount);
                BigDecimal dirtyPrice = BondPricer.price(bond, yield).dirtyPrice();
                BigDecimal cleanPrice = PriceConversions.cleanPrice(bond, dirtyPrice);
                BigDecimal accruedInterest = AccruedInterestCalculator.accruedInterest(bond);

                compareMetric(mismatches, id, dayCount, yield, "clean", cleanPrice.doubleValue(),
                        new BigDecimal(columns[4]).doubleValue(), PRICE_AND_DURATION_TOLERANCE);
                compareMetric(mismatches, id, dayCount, yield, "dirty", dirtyPrice.doubleValue(),
                        new BigDecimal(columns[5]).doubleValue(), PRICE_AND_DURATION_TOLERANCE);
                compareMetric(mismatches, id, dayCount, yield, "accrued", accruedInterest.doubleValue(),
                        new BigDecimal(columns[6]).doubleValue(), PRICE_AND_DURATION_TOLERANCE);

                if (!scenario.zeroCoupon()) {
                    BondRiskResult risk = BondRiskMeasures.calculate(bond, yield);

                    compareMetric(mismatches, id, dayCount, yield, "macaulay",
                            risk.macaulayDuration().doubleValue(), new BigDecimal(columns[7]).doubleValue(),
                            PRICE_AND_DURATION_TOLERANCE);
                    compareMetric(mismatches, id, dayCount, yield, "modified",
                            risk.modifiedDuration().doubleValue(), new BigDecimal(columns[8]).doubleValue(),
                            PRICE_AND_DURATION_TOLERANCE);
                    double quantLibDirty = new BigDecimal(columns[5]).doubleValue();
                    double quantLibConvexity = new BigDecimal(columns[9]).doubleValue();
                    double quantLibBpv = new BigDecimal(columns[10]).doubleValue();

                    compareMetric(mismatches, id, dayCount, yield, "convexity",
                            risk.convexity().doubleValue(), quantLibConvexity, CONVEXITY_TOLERANCE);

                    double secondOrderCorrection =
                            0.5 * quantLibConvexity * quantLibDirty * 1e-8;
                    double observedBpvDifference =
                            risk.dv01().doubleValue() - Math.abs(quantLibBpv);

                    if (hasVerifiedBpvIdentityRow(id, dayCount)) {
                        compareMetric(mismatches, id, dayCount, yield, "BPV second-order identity",
                                observedBpvDifference, secondOrderCorrection, BPV_IDENTITY_TOLERANCE);
                    }

                    double adjustedQuantLibDv01 = -quantLibBpv + secondOrderCorrection;
                    double dv01Difference = risk.dv01().doubleValue() - adjustedQuantLibDv01;

                    if (Math.abs(dv01Difference) > DV01_TOLERANCE) {
                        mismatches.add(formatMismatch(id, dayCount, yield, "DV01 (BPV-adjusted)",
                                Double.toString(risk.dv01().doubleValue()),
                                "adjusted=" + Double.toString(adjustedQuantLibDv01)
                                        + "; signed CSV BPV=" + Double.toString(quantLibBpv),
                                Double.toString(dv01Difference)));
                    }
                }
            } catch (RuntimeException exception) {
                mismatches.add(formatMismatch(id, dayCount, yield, "calculation",
                        exception.getClass().getName() + ": " + exception.getMessage(),
                        "CSV row values",
                        "n/a"));
            }
        }

        assertEquals(90, processedRows, "Expected all 90 data rows from golden_vectors.csv to be processed.");
        assertTrue(mismatches.isEmpty(), () -> String.join(System.lineSeparator(), mismatches));
    }

    private static List<String> readVectorRows() throws IOException {
        InputStream stream = GoldenVectorTest.class.getResourceAsStream(RESOURCE_NAME);

        if (stream == null) {
            throw new IllegalStateException("Missing test resource " + RESOURCE_NAME);
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines()
                    .filter(line -> !line.isBlank())
                    .filter(line -> !line.startsWith("#"))
                    .filter(line -> !line.startsWith("id,"))
                    .toList();
        }
    }

    private static Scenario scenarioFor(String id) {
        return switch (id) {
            case "annual_2y_on_issue" -> new Scenario(
                    LocalDate.of(2026, 1, 1), LocalDate.of(2028, 1, 1), LocalDate.of(2026, 1, 1),
                    new BigDecimal("0.10"), CouponFrequency.ANNUAL, false, false);
            case "semi_5y_on_issue" -> new Scenario(
                    LocalDate.of(2026, 1, 15), LocalDate.of(2031, 1, 15), LocalDate.of(2026, 1, 15),
                    new BigDecimal("0.075"), CouponFrequency.SEMIANNUAL, false, false);
            case "semi_5y_mid_period" -> new Scenario(
                    LocalDate.of(2026, 1, 15), LocalDate.of(2031, 1, 15), LocalDate.of(2026, 4, 10),
                    new BigDecimal("0.075"), CouponFrequency.SEMIANNUAL, false, false);
            case "semi_eom_leap_2y" -> new Scenario(
                    LocalDate.of(2027, 8, 31), LocalDate.of(2029, 8, 31), LocalDate.of(2027, 8, 31),
                    new BigDecimal("0.06"), CouponFrequency.SEMIANNUAL, true, false);
            case "quarterly_mid_period" -> new Scenario(
                    LocalDate.of(2026, 3, 1), LocalDate.of(2029, 3, 1), LocalDate.of(2026, 5, 20),
                    new BigDecimal("0.09"), CouponFrequency.QUARTERLY, false, false);
            case "zero_3y" -> new Scenario(
                    LocalDate.of(2026, 1, 1), LocalDate.of(2029, 1, 1), LocalDate.of(2026, 1, 1),
                    BigDecimal.ZERO, CouponFrequency.ANNUAL, false, true);
            default -> throw new IllegalArgumentException("Unknown golden-vector ID: " + id);
        };
    }

    private static Bond createBond(Scenario scenario, LocalDate settlementDate, String dayCount) {
        if (scenario.zeroCoupon()) {
            return new ZeroCouponBond(
                    FACE_VALUE,
                    scenario.frequency(),
                    scenario.issueDate(),
                    scenario.maturityDate(),
                    settlementDate,
                    dayCount,
                    BusinessDayConvention.UNADJUSTED,
                    "WEEKEND_ONLY");
        }

        return new FixedRateBond(
                FACE_VALUE,
                scenario.couponRate(),
                scenario.frequency(),
                scenario.issueDate(),
                scenario.maturityDate(),
                settlementDate,
                dayCount,
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                scenario.endOfMonth(),
                StubConvention.SHORT_FIRST);
    }

    private static boolean hasVerifiedBpvIdentityRow(String id, String dayCount) {
        boolean onIssueComparison = id.equals("annual_2y_on_issue")
                || id.equals("semi_5y_on_issue");
        boolean supportedThirty360 = dayCount.equals("30/360US")
                || dayCount.equals("30E/360");

        return onIssueComparison && supportedThirty360;
    }

    private static void compareMetric(
            List<String> mismatches,
            String id,
            String dayCount,
            BigDecimal yield,
            String column,
            double engineValue,
            double quantLibValue,
            double tolerance) {
        double difference = engineValue - quantLibValue;

        if (Math.abs(difference) > tolerance) {
            mismatches.add(formatMismatch(id, dayCount, yield, column,
                    Double.toString(engineValue), Double.toString(quantLibValue), Double.toString(difference)));
        }
    }

    private static String formatMismatch(
            String id,
            String dayCount,
            BigDecimal yield,
            String column,
            String engineValue,
            String quantLibValue,
            String difference) {
        return String.format(
                Locale.ROOT,
                "id=%s day-count=%s yield=%s column=%s engine=%s QuantLib=%s difference=%s",
                id,
                dayCount,
                yield.toPlainString(),
                column,
                engineValue,
                quantLibValue,
                difference);
    }

    private record Scenario(
            LocalDate issueDate,
            LocalDate maturityDate,
            LocalDate settlementDate,
            BigDecimal couponRate,
            CouponFrequency frequency,
            boolean endOfMonth,
            boolean zeroCoupon) {
    }
}