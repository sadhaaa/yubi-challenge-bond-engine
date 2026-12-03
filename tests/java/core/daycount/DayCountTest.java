package core.daycount;

import core.instrument.InvalidBondException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link DayCountConvention} implementations and {@link DayCountRegistry}.
 */
class DayCountTest {

    private static final MathContext MC = MathContext.DECIMAL128;

    private final DayCountConvention thirty360US = DayCountRegistry.resolve("30/360US");
    private final DayCountConvention thirtyE360 = DayCountRegistry.resolve("30E/360");
    private final DayCountConvention act360 = DayCountRegistry.resolve("ACT/360");
    private final DayCountConvention act365F = DayCountRegistry.resolve("ACT/365F");
    private final DayCountConvention actActIsda = DayCountRegistry.resolve("ACT/ACT-ISDA");

    @Test
    void allFiveConventionsOnCrossYearMonthEndInterval() {
        // 2027-07-01 to 2028-03-31: 184 days in 2027 (non-leap) + 90 days in 2028 (leap) = 274 days
        LocalDate start = LocalDate.of(2027, 7, 1);
        LocalDate end = LocalDate.of(2028, 3, 31);

        // 30/360US: d1=1, d2=31 (unchanged since d1 < 30) -> 360 - 120 + 30 = 270
        assertEquals(270L, thirty360US.dayCount(start, end));
        assertClose(new BigDecimal("270").divide(new BigDecimal("360"), MC),
                thirty360US.yearFraction(start, end));

        // 30E/360: d1=1, d2=30 -> 360 - 120 + 29 = 269
        assertEquals(269L, thirtyE360.dayCount(start, end));
        assertClose(new BigDecimal("269").divide(new BigDecimal("360"), MC),
                thirtyE360.yearFraction(start, end));

        // ACT/360: 274 / 360
        assertEquals(274L, act360.dayCount(start, end));
        assertClose(new BigDecimal("274").divide(new BigDecimal("360"), MC),
                act360.yearFraction(start, end));

        // ACT/365F: 274 / 365
        assertEquals(274L, act365F.dayCount(start, end));
        assertClose(new BigDecimal("274").divide(new BigDecimal("365"), MC),
                act365F.yearFraction(start, end));

        // ACT/ACT-ISDA: 184/365 + 90/366
        assertEquals(274L, actActIsda.dayCount(start, end));
        BigDecimal expectedIsda = new BigDecimal("184").divide(new BigDecimal("365"), MC)
                .add(new BigDecimal("90").divide(new BigDecimal("366"), MC), MC);
        assertClose(expectedIsda, actActIsda.yearFraction(start, end));
    }

    @Test
    void allFiveConventionsOnLeapFeb29ToAug31() {
        // 2028-02-29 to 2028-08-31: 1 + 31 + 30 + 31 + 30 + 31 + 30 = 184 days (all in leap year 2028)
        LocalDate start = LocalDate.of(2028, 2, 29);
        LocalDate end = LocalDate.of(2028, 8, 31);

        // 30/360US: start is last day of Feb -> d1=30; d2=31 and d1=30 -> d2=30 -> 180
        assertEquals(180L, thirty360US.dayCount(start, end));
        assertClose(new BigDecimal("0.5"), thirty360US.yearFraction(start, end));

        // 30E/360: d1=29, d2=30 -> 180 + (30-29) = 181
        assertEquals(181L, thirtyE360.dayCount(start, end));
        assertClose(new BigDecimal("181").divide(new BigDecimal("360"), MC),
                thirtyE360.yearFraction(start, end));

        // ACT/360: 184 / 360
        assertEquals(184L, act360.dayCount(start, end));
        assertClose(new BigDecimal("184").divide(new BigDecimal("360"), MC),
                act360.yearFraction(start, end));

        // ACT/365F: 184 / 365
        assertEquals(184L, act365F.dayCount(start, end));
        assertClose(new BigDecimal("184").divide(new BigDecimal("365"), MC),
                act365F.yearFraction(start, end));

        // ACT/ACT-ISDA: 184 / 366
        assertEquals(184L, actActIsda.dayCount(start, end));
        assertClose(new BigDecimal("184").divide(new BigDecimal("366"), MC),
                actActIsda.yearFraction(start, end));
    }

    @Test
    void monthEndAndFebruaryEdgeCases() {
        // Non-leap Feb end to leap Feb end
        LocalDate feb28 = LocalDate.of(2027, 2, 28);
        LocalDate feb29 = LocalDate.of(2028, 2, 29);
        assertEquals(360L, thirty360US.dayCount(feb28, feb29));
        assertClose(BigDecimal.ONE, thirty360US.yearFraction(feb28, feb29));
        assertEquals(361L, thirtyE360.dayCount(feb28, feb29));

        // In leap year 2028, Feb 28 is NOT the last day of February
        LocalDate feb28Leap = LocalDate.of(2028, 2, 28);
        LocalDate mar31Leap = LocalDate.of(2028, 3, 31);
        assertEquals(33L, thirty360US.dayCount(feb28Leap, mar31Leap));
        assertEquals(32L, thirtyE360.dayCount(feb28Leap, mar31Leap));

        // 31st to 31st
        LocalDate jan31 = LocalDate.of(2026, 1, 31);
        LocalDate mar31 = LocalDate.of(2026, 3, 31);
        assertEquals(60L, thirty360US.dayCount(jan31, mar31));
        assertEquals(60L, thirtyE360.dayCount(jan31, mar31));

        // Full leap year in ACT/ACT-ISDA = 1.0
        assertClose(BigDecimal.ONE,
                actActIsda.yearFraction(LocalDate.of(2028, 1, 1), LocalDate.of(2029, 1, 1)));
    }

    @Test
    void sameDateGivesZeroAndSupportsCustomStrategyRegistration() {
        LocalDate date = LocalDate.of(2026, 6, 15);
        assertEquals(0L, thirty360US.dayCount(date, date));
        assertEquals(BigDecimal.ZERO, actActIsda.yearFraction(date, date));

        assertThrows(InvalidBondException.class, () -> DayCountRegistry.resolve("UNKNOWN"));

        DayCountConvention custom = new DayCountConvention() {
            @Override
            public String name() {
                return "ACT/364";
            }

            @Override
            public long dayCount(LocalDate startDate, LocalDate endDate) {
                return java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate);
            }

            @Override
            public BigDecimal yearFraction(LocalDate startDate, LocalDate endDate) {
                return BigDecimal.valueOf(dayCount(startDate, endDate))
                        .divide(BigDecimal.valueOf(364), MC);
            }
        };
        DayCountRegistry.register(custom);
        assertClose(new BigDecimal("0.5"),
                DayCountRegistry.resolve("ACT/364")
                        .yearFraction(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 7, 2)));
    }

    private static void assertClose(BigDecimal expected, BigDecimal actual) {
        BigDecimal diff = expected.subtract(actual).abs();
        assertEquals(0, diff.compareTo(new BigDecimal("1e-12")) <= 0 ? 0 : 1,
                "Expected " + expected + " but got " + actual);
    }
}
