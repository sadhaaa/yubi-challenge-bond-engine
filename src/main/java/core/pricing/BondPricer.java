package core.pricing;

import core.calendar.BusinessCalendar;
import core.calendar.CalendarRegistry;
import core.cashflow.CashFlow;
import core.cashflow.CashFlowGenerator;
import core.daycount.DayCountConvention;
import core.daycount.DayCountRegistry;
import core.instrument.Bond;
import core.instrument.InvalidBondException;
import core.instrument.ZeroCouponBond;
import core.schedule.CouponPeriod;
import core.schedule.CouponSchedule;
import core.schedule.ScheduleGenerator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.List;

/**
 * Stateless bond pricing engine computing dirty present value using {@link BigDecimal}
 * arithmetic as the single calculation path.
 *
 * <p><strong>Pricing Formula &amp; Compounding Assumption:</strong></p>
 * <p>Assumes periodic discrete compounding at frequency {@code f} ({@code 1, 2, 4, or 12}
 * periods per year) with annual nominal yield {@code y} such that {@code 1 + y / f > 0}.</p>
 * <p>For coupon-bearing bonds ({@code FixedRateBond} and {@code AmortizingBond}):</p>
 * <pre>
 * dirtyPrice = sum_{k=1..N} CF_k / (1 + y / f)^(w + k - 1)
 * </pre>
 * <p>where cash flows with {@code paymentDate <= settlementDate} are excluded, {@code k = 1, 2, ..., N}
 * indexes the remaining future cash flows in chronological order, and</p>
 * <pre>
 * w = yearFraction(settlementDate, nextCouponDate) / yearFraction(previousCouponDate, nextCouponDate)
 * </pre>
 * <p>is the fraction of the current coupon period remaining from {@code settlementDate} to the next
 * coupon payment date under the bond's {@link DayCountConvention}.</p>
 * <p>For {@link ZeroCouponBond}, there are no periodic coupon periods, so the single redemption
 * cash flow at maturity is discounted over {@code w = f * yearFraction(settlementDate, redemptionDate)}
 * compounding periods ({@code k = 1}).</p>
 */
public final class BondPricer {

    private static final MathContext MC = MathContext.DECIMAL128;

    private BondPricer() {
    }

    /**
     * Prices {@code bond} at the given annual nominal {@code yield}, resolving the bond's
     * day-count convention and calendar via {@link DayCountRegistry} and {@link CalendarRegistry}.
     *
     * @param bond immutable bond instrument (non-null)
     * @param yield annual nominal yield as a decimal (e.g. {@code 0.08} for 8%)
     * @return immutable {@link BondPriceResult}
     * @throws InvalidBondException if {@code bond} or {@code yield} is null or {@code 1 + yield / f <= 0}
     */
    public static BondPriceResult price(Bond bond, BigDecimal yield) {
        if (bond == null) {
            throw new InvalidBondException("bond must not be null.");
        }
        DayCountConvention dayCount = DayCountRegistry.resolve(bond.dayCountConvention());
        BusinessCalendar calendar = CalendarRegistry.resolve(bond.calendarReference());
        return price(bond, yield, dayCount, calendar);
    }

    /**
     * Prices {@code bond} at the given annual nominal {@code yield} using explicit
     * {@link DayCountConvention} and {@link BusinessCalendar} strategies.
     *
     * @param bond immutable bond instrument (non-null)
     * @param yield annual nominal yield as a decimal
     * @param dayCount day-count convention strategy (non-null)
     * @param calendar business calendar (non-null)
     * @return immutable {@link BondPriceResult}
     * @throws InvalidBondException if any argument is null, {@code 1 + yield / f <= 0}, or no future cash flows remain
     */
    public static BondPriceResult price(
            Bond bond,
            BigDecimal yield,
            DayCountConvention dayCount,
            BusinessCalendar calendar) {

        if (bond == null || yield == null || dayCount == null || calendar == null) {
            throw new InvalidBondException("bond, yield, dayCount, and calendar must not be null.");
        }

        BigDecimal frequency = BigDecimal.valueOf(bond.frequency().periodsPerYear());
        BigDecimal compoundingBase = BigDecimal.ONE.add(yield.divide(frequency, MC), MC);
        if (compoundingBase.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidBondException(
                    "Invalid yield (" + yield + "): 1 + y/f must be strictly positive.");
        }

        LocalDate settlement = bond.settlementDate();
        List<CashFlow> remainingFlows = CashFlowGenerator.generate(bond, dayCount, calendar).stream()
                .filter(cf -> cf.paymentDate().isAfter(settlement))
                .toList();

        if (remainingFlows.isEmpty()) {
            throw new InvalidBondException("No future cash flows remain after settlementDate " + settlement);
        }

        BigDecimal w = computeRemainingPeriodFraction(bond, settlement, remainingFlows.getFirst(), dayCount, calendar, frequency);

        BigDecimal dirtyPrice = BigDecimal.ZERO;
        for (int i = 0; i < remainingFlows.size(); i++) {
            BigDecimal exponent = w.add(BigDecimal.valueOf(i), MC);
            BigDecimal discountFactor = BigDecimalMath.pow(compoundingBase, exponent, MC);
            BigDecimal pv = remainingFlows.get(i).totalAmount().divide(discountFactor, MC);
            dirtyPrice = dirtyPrice.add(pv, MC);
        }

        return new BondPriceResult(dirtyPrice, yield, settlement, w, remainingFlows.size());
    }

    private static BigDecimal computeRemainingPeriodFraction(
            Bond bond,
            LocalDate settlement,
            CashFlow nextCashFlow,
            DayCountConvention dayCount,
            BusinessCalendar calendar,
            BigDecimal frequency) {

        if (bond instanceof ZeroCouponBond) {
            BigDecimal yearsRemaining = dayCount.yearFraction(settlement, nextCashFlow.paymentDate());
            return yearsRemaining.multiply(frequency, MC);
        }

        CouponSchedule schedule = ScheduleGenerator.generate(
                bond.issueDate(),
                bond.maturityDate(),
                bond.frequency(),
                bond.businessDayConvention(),
                calendar,
                bond.endOfMonth(),
                bond.stubConvention());

        CouponPeriod currentPeriod = schedule.currentPeriod(settlement)
                .orElseThrow(() -> new InvalidBondException(
                        "Settlement date " + settlement + " does not fall within any coupon period."));

        BigDecimal fullPeriodFraction = dayCount.yearFraction(
                currentPeriod.accrualStartDate(), currentPeriod.accrualEndDate());
        BigDecimal remainingFraction = dayCount.yearFraction(
                settlement, currentPeriod.accrualEndDate());

        return remainingFraction.divide(fullPeriodFraction, MC);
    }
}
